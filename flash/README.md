# flash/ — NodeMCU ESP8266 attendance scanner firmware

This is the IoT half of the Smart Attendance System. It reads an RFID card on an
MFRC522 reader, shows status on an SSD1315 OLED, and talks MQTT to the Java
desktop app.

```
RC522 ──SPI──┐
             ├── NodeMCU ESP8266 ──WiFi──> Mosquitto ──MQTT──> Java app ──> MySQL
SSD1315 ──I2C┘                              (attendance/scan)     (attendance/result)
```

## Build

[PlatformIO](https://platformio.org) is the only toolchain needed:

```sh
cd flash
pio run                 # compile
pio run -t upload       # flash over USB
pio device monitor      # 115200 baud, serial logs
```

Edit `src/config.h` first: `WIFI_SSID`, `WIFI_PASS`, and `MQTT_BROKER` (the LAN
IP of the machine running the Java app) are placeholders. They can also be
overridden from `platformio.ini` build flags without touching the source.

## Wiring

Transcribed from `iot/image_ee10702f.jpg` (pinout table) and
`iot/image_588f4d6e.jpg` (hand schematic). Both modules share the 3V3 and GND
rails on the NodeMCU.

### SSD1315 OLED — I2C

| OLED pin | NodeMCU | GPIO | Notes |
|---|---|---|---|
| VCC | 3V3 | — | 3.3 V only |
| GND | GND | — | |
| SCL / SCK | D1 | GPIO5 | clock |
| SDA | D2 | GPIO4 | data |

Address `0x3C` (set `board::OledAddr` to `0x3D` for the other variant).

### MFRC522 RFID — SPI (ESP8266 HSPI)

| RC522 pin | NodeMCU | GPIO | Notes |
|---|---|---|---|
| 3.3V | 3V3 | — | never 5 V |
| GND | GND | — | |
| RST | D3 | GPIO0 | reset |
| SDA (SS) | D8 | GPIO15 | chip select |
| MOSI | D7 | GPIO13 | |
| MISO | D6 | GPIO12 | |
| SCK | D5 | GPIO14 | |
| IRQ | — | — | unconnected; the reader is polled |

> The hand-drawn schematic labels MOSI on D5 and SCK on D7. Those two are
> transposed: ESP8266 hardware SPI (HSPI) is MOSI=GPIO13/D7 and SCK=GPIO14/D5,
> which is what the pinout table shows and what the firmware uses. Wire MOSI to
> **D7** and SCK to **D5**.

### Boot-time strapping pins

Two of the pins in this design are also ESP8266 strapping pins, so the board
needs a little help to boot reliably:

- **GPIO15 / D8 (RC522 SDA/SS)** must be LOW while resetting. The NodeMCU board
  has a 10 kΩ pull-down already; add one if you wired a bare ESP-12E.
- **GPIO0 / D3 (RC522 RST)** must be HIGH while resetting. Add a 10 kΩ pull-up
  to 3.3 V on the RST line — the MFRC522 breakout does not provide one.
- If the module brown-outs on every card read (the LED flickers, the ESP
  reboots), power the RC522 from a separate 3.3 V supply and tie the grounds.
  The onboard 3.3 V regulator is marginal for the antenna burst.

## MQTT contract

Both topics are configurable in `src/config.h` and must match
`src/main/resources/db.properties` on the Java side.

| Direction | Topic | Payload | Example |
|---|---|---|---|
| device → app | `attendance/scan` | card UID, uppercase hex, no separators | `A1B2C3D4` |
| app → device | `attendance/result` | `CODE\|name\|hh:mm` | `TIME_IN\|Juan Dela Cruz\|07:32` |

`CODE` is one of the names in `com.model.ScanResult`: `TIME_IN`, `TIME_OUT`,
`INVALID_CARD`, `OUT_OF_BOUNDS`. The device waits 4 s for a result and then
reports "no answer from server".

## OLED screens

| Screen | When |
|---|---|
| `BOOTING` + link status | WiFi or MQTT is still coming up |
| `TAP YOUR CARD` | connected and idle |
| `SENDING` + UID | scan published |
| `CHECKING` + UID | published, waiting on the app |
| result headline, name, time | a result arrived |
| `OFFLINE` + reason | link lost, broker refused, or no server answer |

The onboard LED on GPIO2/D4 blinks fast while awaiting a result, slow while
offline, and heartbeat-slow when idle.

## Source layout

| File | Responsibility |
|---|---|
| `src/config.h` | pin map, site settings, timings, logging switch |
| `src/protocol.h/.cpp` | encode/decode of the `CODE\|name\|time` result payload |
| `src/rfid.h/.cpp` | MFRC522 polling, UID formatting, antenna recovery |
| `src/link.h/.cpp` | WiFi + MQTT with non-blocking reconnects |
| `src/screen.h/.cpp` | SSD1315 screens |
| `src/main.cpp` | `setup()`/`loop()` state machine |

## Server-side note

The desktop app subscribes to `attendance/scan` (`com.mqtt.MqttListener`) and
has a `publish(topic, payload)` helper, but nothing registers a `ScanListener`
yet, so scans are received and no result is sent back. Until that is wired, the
device shows the scan as sent and then times out on the OLED.

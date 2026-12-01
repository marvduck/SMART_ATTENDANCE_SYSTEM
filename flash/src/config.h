#pragma once

#include <Arduino.h>

// Board wiring — transcribed from iot/image_ee10702f.jpg (pinout table) and
// iot/image_588f4d6e.jpg (hand schematic). NodeMCU label -> GPIO in comments.
namespace board {
// SSD1315 OLED, I2C
constexpr uint8_t OledSda = 4;    // D2
constexpr uint8_t OledScl = 5;    // D1
constexpr uint8_t OledAddr = 0x3C;

// MFRC522 RFID, SPI (ESP8266 HSPI)
constexpr uint8_t RfidCs = 15;    // D8  SDA(SS)
constexpr uint8_t RfidRst = 0;    // D3  RST
constexpr uint8_t RfidMosi = 13;  // D7
constexpr uint8_t RfidMiso = 12;  // D6
constexpr uint8_t RfidSck = 14;   // D5
// RC522 IRQ is left unconnected on this build; the reader is polled instead.

constexpr uint8_t StatusLed = 2;  // D4, the onboard LED. No external wiring.
}  // namespace board

// ---- Site settings ---------------------------------------------------------
// Override any of these from platformio.ini build_flags, or edit the defaults.
#ifndef WIFI_SSID
#define WIFI_SSID "DEIHS-LAB"
#endif
#ifndef WIFI_PASS
#define WIFI_PASS "change-me"
#endif
#ifndef MQTT_BROKER
#define MQTT_BROKER "192.168.1.100"  // the desktop running the Java app
#endif
#ifndef MQTT_PORT
#define MQTT_PORT 1883
#endif

// Must match src/main/resources/db.properties on the Java side.
#define TOPIC_SCAN "attendance/scan"
#define TOPIC_RESULT "attendance/result"

#ifndef SCAN_INTERVAL_MS
#define SCAN_INTERVAL_MS 150      // how often the antenna is polled for a card
#endif
#ifndef RETAP_LOCKOUT_MS
#define RETAP_LOCKOUT_MS 4000     // ignore the same UID this long after a tap
#endif
#ifndef RESULT_TIMEOUT_MS
#define RESULT_TIMEOUT_MS 4000    // wait for the Java app to answer a scan
#endif
#ifndef RESULT_HOLD_MS
#define RESULT_HOLD_MS 3500       // how long a result stays on the OLED
#endif
#ifndef MQTT_RETRY_MS
#define MQTT_RETRY_MS 5000
#endif
#ifndef WIFI_RETRY_MS
#define WIFI_RETRY_MS 10000
#endif
#ifndef REDETECT_MS
#define REDETECT_MS 120000        // re-init the reader if it stays quiet
#endif
#ifndef DEBUG_LOGS
#define DEBUG_LOGS 1
#endif
#ifndef SERIAL_BAUD
#define SERIAL_BAUD 115200
#endif

#if DEBUG_LOGS
#define LOGF(...) Serial.printf(__VA_ARGS__)
#else
#define LOGF(...) \
    do {          \
    } while (0)
#endif

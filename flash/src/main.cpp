#include <Arduino.h>

#include "config.h"
#include "link.h"
#include "protocol.h"
#include "rfid.h"
#include "screen.h"

namespace {

constexpr unsigned long NOTICE_MS = 2000;  // OLED status refresh cadence
constexpr unsigned long WAITING_MS = 700;  // before "SENDING" becomes "CHECKING"

enum class Phase { Connecting, Ready, Awaiting, Hold };

ScanLink link;
CardReader reader;
Screen screen;

Phase phase = Phase::Connecting;
String lastUid;
String faultReason;
unsigned long lastTapMs = 0;
unsigned long phaseSince = 0;
unsigned long nextPollMs = 0;
bool waitingShown = false;

void enter(Phase next) {
    phase = next;
    phaseSince = millis();
}

void driveLed(unsigned long now) {
    // GPIO2 drives the onboard LED active-low.
    if (phase == Phase::Awaiting) {
        digitalWrite(board::StatusLed, ((now / 100) % 2) == 0 ? LOW : HIGH);
        return;
    }
    if (!link.online()) {
        digitalWrite(board::StatusLed, ((now / 500) % 4) == 0 ? LOW : HIGH);
        return;
    }
    digitalWrite(board::StatusLed, ((now / 2000) % 2) == 0 ? LOW : HIGH);
}

void pollCard(unsigned long now) {
    if (now < nextPollMs) return;
    nextPollMs = now + SCAN_INTERVAL_MS;

    String uid;
    if (!reader.readUid(uid)) return;
    if (uid == lastUid && now - lastTapMs < RETAP_LOCKOUT_MS) return;

    lastUid = uid;
    lastTapMs = now;

    if (!link.publishScan(uid)) {
        LOGF("[scan] %s dropped, broker unreachable\n", uid.c_str());
        faultReason = "broker unreachable";
        screen.offline(faultReason);
        enter(Phase::Connecting);
        return;
    }

    LOGF("[scan] %s -> %s\n", uid.c_str(), TOPIC_SCAN);
    waitingShown = false;
    screen.sending(uid);
    enter(Phase::Awaiting);
}

}  // namespace

void setup() {
    pinMode(board::StatusLed, OUTPUT);
    digitalWrite(board::StatusLed, HIGH);  // LED off

    Serial.begin(SERIAL_BAUD);
    LOGF("\n[boot] smart attendance node, chip %s\n", String(ESP.getChipId(), HEX).c_str());

    if (!screen.begin()) LOGF("[oled] init failed\n");
    screen.boot("linking up");

    reader.begin();
    link.begin();
}

void loop() {
    link.loop();

    const unsigned long now = millis();
    driveLed(now);

    switch (phase) {
        case Phase::Connecting:
            if (link.online()) {
                faultReason = "";
                screen.ready(link.statusText());
                enter(Phase::Ready);
            } else if (now - phaseSince >= NOTICE_MS) {
                phaseSince = now;
                screen.offline(faultReason.length() > 0 ? faultReason : link.statusText());
            }
            break;

        case Phase::Ready:
            if (!link.online()) {
                faultReason = "";
                screen.offline(link.statusText());
                enter(Phase::Connecting);
                break;
            }
            if (now - phaseSince >= NOTICE_MS) {
                phaseSince = now;
                screen.ready(link.statusText());
            }
            pollCard(now);
            break;

        case Phase::Awaiting: {
            protocol::Result result;
            if (link.takeResult(result)) {
                LOGF("[scan] result %s %s\n", protocol::headline(result), result.name.c_str());
                screen.result(result);
                enter(Phase::Hold);
                break;
            }
            if (!waitingShown && now - phaseSince >= WAITING_MS) {
                waitingShown = true;
                screen.waiting(lastUid);
            }
            if (now - phaseSince >= RESULT_TIMEOUT_MS) {
                LOGF("[scan] no result for %s\n", lastUid.c_str());
                faultReason = "no answer from server";
                screen.offline(faultReason);
                enter(Phase::Hold);
            }
            break;
        }

        case Phase::Hold:
            if (now - phaseSince < RESULT_HOLD_MS) break;
            faultReason = "";
            enter(link.online() ? Phase::Ready : Phase::Connecting);
            break;
    }
}

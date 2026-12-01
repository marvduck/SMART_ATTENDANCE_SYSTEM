#include "rfid.h"

#include <SPI.h>

namespace {
String formatUid(const MFRC522::Uid& uid) {
    String out;
    out.reserve(uid.size * 2);
    for (byte i = 0; i < uid.size; i++) {
        if (uid.uidByte[i] < 0x10) out += '0';
        out += String(uid.uidByte[i], HEX);
    }
    out.toUpperCase();
    return out;
}
}  // namespace

void CardReader::begin() {
    SPI.begin();
    _mfrc.PCD_Init();  // ends with PCD_AntennaOn()
#if DEBUG_LOGS
    _mfrc.PCD_DumpVersionToSerial();
#endif
    _lastSeenMs = millis();
    _ready = true;
}

bool CardReader::readUid(String& uid) {
    if (!_ready) return false;
    const unsigned long now = millis();

    // The RC522 can latch into a dead state after a supply dip; a quiet
    // antenna for a long stretch is the only symptom we get, so re-init it.
    if (now - _lastSeenMs >= REDETECT_MS) reinit("antenna quiet");

    if (!_mfrc.PICC_IsNewCardPresent()) return false;
    if (!_mfrc.PICC_ReadCardSerial()) return false;

    _lastSeenMs = now;
    uid = formatUid(_mfrc.uid);
    _mfrc.PICC_HaltA();  // REQA skips halted cards, so a held card is not a re-tap
    return uid.length() > 0;
}

void CardReader::reinit(const char* why) {
    LOGF("[rfid] re-init: %s\n", why);
    _mfrc.PCD_Init();
    _lastSeenMs = millis();
}

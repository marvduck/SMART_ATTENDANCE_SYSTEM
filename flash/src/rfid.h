#pragma once

#include <Arduino.h>
#include <MFRC522.h>

#include "config.h"

class CardReader {
  public:
    void begin();

    // True once per presented card. The UID is uppercase hex with no
    // separators, e.g. "A1B2C3D4".
    bool readUid(String& uid);

  private:
    void reinit(const char* why);

    MFRC522 _mfrc{board::RfidCs, board::RfidRst};
    unsigned long _lastSeenMs = 0;
    bool _ready = false;
};

#pragma once

#include <Arduino.h>

// Wire contract with the Java desktop app (com.mqtt.MqttListener).
//
//   uplink   attendance/scan    payload = card UID, uppercase hex, no spaces
//                               e.g. "A1B2C3D4"  (matches DaoSupport.normalizeUid)
//   downlink attendance/result  payload = "<CODE>|<name>|<hh:mm>"
//                               e.g. "TIME_IN|Juan Dela Cruz|07:32"
//
// <CODE> uses the exact names of com.model.ScanResult so both ends stay in step.
namespace protocol {

enum class Outcome { TimeIn, TimeOut, InvalidCard, OutOfBounds };

struct Result {
    Outcome outcome = Outcome::InvalidCard;
    String name;
    String clock;
};

// False when the payload is malformed or carries an unknown code.
bool decodeResult(const String& payload, Result& out);

// Short OLED label for the outcome.
const char* headline(const Result& r);
bool accepted(Outcome o);

}  // namespace protocol

#include "protocol.h"

namespace protocol {

static String field(const String& s, int& from) {
    const int bar = s.indexOf('|', from);
    const int end = bar < 0 ? static_cast<int>(s.length()) : bar;
    String value = s.substring(from, end);
    from = end + 1;
    value.trim();
    return value;
}

bool decodeResult(const String& payload, Result& out) {
    int from = 0;
    const String code = field(payload, from);
    if (code.length() == 0) return false;

    Outcome o;
    if (code == "TIME_IN") o = Outcome::TimeIn;
    else if (code == "TIME_OUT") o = Outcome::TimeOut;
    else if (code == "INVALID_CARD") o = Outcome::InvalidCard;
    else if (code == "OUT_OF_BOUNDS") o = Outcome::OutOfBounds;
    else return false;

    out.outcome = o;
    out.name = field(payload, from);
    out.clock = field(payload, from);
    return true;
}

const char* headline(const Result& r) {
    switch (r.outcome) {
        case Outcome::TimeIn: return "TIME IN";
        case Outcome::TimeOut: return "TIME OUT";
        case Outcome::InvalidCard: return "INVALID CARD";
        case Outcome::OutOfBounds: return "NOT IN SCHEDULE";
    }
    return "UNKNOWN";
}

bool accepted(Outcome o) {
    return o == Outcome::TimeIn || o == Outcome::TimeOut;
}

}  // namespace protocol

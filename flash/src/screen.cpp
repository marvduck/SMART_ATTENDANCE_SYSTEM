#include "screen.h"

namespace {
constexpr int16_t W = 128;
constexpr uint8_t GLYPH = 6;  // px per character at text size 1

String fit(const String& text, uint8_t size) {
    const uint8_t maxChars = static_cast<uint8_t>(W / (GLYPH * size));
    if (text.length() <= maxChars) return text;
    return text.substring(0, maxChars - 1) + ".";
}
}  // namespace

bool Screen::begin() {
    Wire.begin(board::OledSda, board::OledScl);
    // periphBegin=false keeps our SDA/SCL choice from being overwritten.
    return _oled.begin(SSD1306_SWITCHCAPVCC, board::OledAddr, true, false);
}

void Screen::chrome() {
    _oled.clearDisplay();
    _oled.fillRect(0, 0, W, 8, SSD1306_WHITE);
    _oled.setTextColor(SSD1306_BLACK);
    _oled.setTextSize(1);
    _oled.setCursor(0, 0);
    _oled.print(" SMART ATTENDANCE");
    _oled.setTextColor(SSD1306_WHITE);
}

void Screen::row(int16_t y, const String& text, uint8_t size) {
    _oled.setTextSize(size);
    _oled.setCursor(0, y);
    _oled.print(fit(text, size));
}

void Screen::center(int16_t y, const String& text, uint8_t size) {
    const String clipped = fit(text, size);
    const int16_t x = (W - static_cast<int16_t>(clipped.length()) * GLYPH * size) / 2;
    _oled.setTextSize(size);
    _oled.setCursor(max(0, x), y);
    _oled.print(clipped);
}

void Screen::footer(const String& text) {
    _oled.drawLine(0, 54, W, 54, SSD1306_WHITE);
    row(56, text);
}

void Screen::boot(const String& status) {
    chrome();
    center(18, "BOOTING", 2);
    row(38, status);
    footer("DEIHS / JAVAFIGHTERS");
    _oled.display();
}

void Screen::ready(const String& status) {
    chrome();
    center(14, "TAP YOUR", 2);
    center(32, "CARD", 2);
    footer(status);
    _oled.display();
}

void Screen::sending(const String& uid) {
    chrome();
    center(14, "SENDING", 2);
    row(34, uid);
    footer(TOPIC_SCAN);
    _oled.display();
}

void Screen::waiting(const String& uid) {
    chrome();
    center(14, "CHECKING", 2);
    row(34, uid);
    footer("waiting for server");
    _oled.display();
}

void Screen::result(const protocol::Result& r) {
    chrome();
    const String head = protocol::headline(r);
    const uint8_t size = head.length() <= 10 ? 2 : 1;
    center(size == 2 ? 12 : 18, head, size);
    row(32, r.name.length() > 0 ? r.name : String("(unknown card)"));
    const bool ok = protocol::accepted(r.outcome);
    row(42, r.clock.length() > 0 ? r.clock : String(ok ? "recorded" : "not recorded"));
    footer(ok ? "access granted" : "access denied");
    _oled.display();
}

void Screen::offline(const String& reason) {
    chrome();
    center(14, "OFFLINE", 2);
    row(34, reason);
    footer("retrying automatically");
    _oled.display();
}

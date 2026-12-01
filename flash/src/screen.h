#pragma once

#include <Adafruit_GFX.h>
#include <Adafruit_SSD1306.h>
#include <Arduino.h>
#include <Wire.h>

#include "config.h"
#include "protocol.h"

// SSD1315 128x64 panel, driven by the SSD1306 controller over I2C.
// Each method repaints the whole screen; nothing is animated between calls.
class Screen {
  public:
    bool begin();

    void boot(const String& status);
    void ready(const String& status);
    void sending(const String& uid);
    void waiting(const String& uid);
    void result(const protocol::Result& r);
    void offline(const String& reason);

  private:
    void chrome();
    void center(int16_t y, const String& text, uint8_t size);
    void row(int16_t y, const String& text, uint8_t size = 1);
    void footer(const String& text);

    Adafruit_SSD1306 _oled{128, 64, &Wire, -1};
};

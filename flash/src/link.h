#pragma once

#include <Arduino.h>
#include <ESP8266WiFi.h>
#include <PubSubClient.h>

#include "protocol.h"

// WiFi + MQTT transport to the Java desktop app. Everything is non-blocking:
// loop() is called from the main loop and reconnect attempts are rate-limited.
class ScanLink {
  public:
    void begin();
    void loop();

    // PubSubClient and the WiFi driver expose no const accessors.
    bool online();
    bool wifiUp();
    String statusText();

    bool publishScan(const String& uid);
    bool takeResult(protocol::Result& out);

  private:
    void maintainWifi();
    void maintainMqtt();
    void subscribe();
    void onMessage(char* topic, uint8_t* payload, unsigned int len);

    WiFiClient _socket;
    PubSubClient _mqtt;
    String _clientId;
    unsigned long _nextMqttMs = 0;
    unsigned long _nextWifiMs = 0;
    unsigned long _wifiAttemptMs = 0;
    bool _wifiAttempting = false;
    bool _subscribed = false;
    bool _resultReady = false;
    String _resultPayload;
};

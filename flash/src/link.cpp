#include "link.h"

#include <cstring>

#include "config.h"

void ScanLink::begin() {
    WiFi.persistent(false);
    WiFi.setAutoReconnect(false);  // reconnects are driven by maintainWifi()
    _clientId = String("nodemcu-") + String(ESP.getChipId(), HEX);

    IPAddress broker;
    if (broker.fromString(MQTT_BROKER)) _mqtt.setServer(broker, MQTT_PORT);
    else _mqtt.setServer(MQTT_BROKER, MQTT_PORT);

    _mqtt.setClient(_socket);
    _mqtt.setKeepAlive(30);
    _mqtt.setBufferSize(256);
    _mqtt.setCallback([this](char* topic, uint8_t* payload, unsigned int len) {
        onMessage(topic, payload, len);
    });

    maintainWifi();
}

void ScanLink::loop() {
    maintainWifi();
    maintainMqtt();
    if (_mqtt.connected()) _mqtt.loop();
}

bool ScanLink::online() { return _mqtt.connected(); }

bool ScanLink::wifiUp() { return WiFi.status() == WL_CONNECTED; }

void ScanLink::maintainWifi() {
    const unsigned long now = millis();
    if (WiFi.status() == WL_CONNECTED) {
        if (_wifiAttempting) {
            _wifiAttempting = false;
            LOGF("[wifi] connected as %s\n", WiFi.localIP().toString().c_str());
        }
        return;
    }

    if (!_wifiAttempting) {
        if (now < _nextWifiMs) return;
        _wifiAttempting = true;
        _wifiAttemptMs = now;
        WiFi.mode(WIFI_STA);
        WiFi.begin(WIFI_SSID, WIFI_PASS);
        LOGF("[wifi] connecting to %s\n", WIFI_SSID);
        return;
    }

    // An association can stall forever when the access point is out of range;
    // tear it down and let the next pass start a clean attempt.
    if (now - _wifiAttemptMs >= WIFI_RETRY_MS) {
        WiFi.disconnect();
        _wifiAttempting = false;
        _nextWifiMs = now;
        LOGF("[wifi] retrying\n");
    }
}

void ScanLink::maintainMqtt() {
    if (_mqtt.connected()) {
        if (!_subscribed) subscribe();
        return;
    }
    _subscribed = false;
    if (WiFi.status() != WL_CONNECTED) return;

    const unsigned long now = millis();
    if (now < _nextMqttMs) return;
    _nextMqttMs = now + MQTT_RETRY_MS;

    if (_mqtt.connect(_clientId.c_str())) {
        LOGF("[mqtt] connected to %s:%d\n", MQTT_BROKER, MQTT_PORT);
        subscribe();
    } else {
        LOGF("[mqtt] connect failed, state=%d\n", _mqtt.state());
    }
}

void ScanLink::subscribe() {
    _subscribed = _mqtt.subscribe(TOPIC_RESULT, 0);
    if (!_subscribed) LOGF("[mqtt] subscribe failed\n");
}

void ScanLink::onMessage(char* topic, uint8_t* payload, unsigned int len) {
    if (strcmp(topic, TOPIC_RESULT) != 0) return;
    // The payload is not NUL-terminated; the ESP8266 String has no
    // (char*, length) constructor, so copy it through concat().
    _resultPayload = "";
    _resultPayload.reserve(len);
    _resultPayload.concat(reinterpret_cast<const char*>(payload), len);
    _resultReady = true;
}

bool ScanLink::publishScan(const String& uid) {
    if (!_mqtt.connected()) return false;
    return _mqtt.publish(TOPIC_SCAN, uid.c_str());
}

bool ScanLink::takeResult(protocol::Result& out) {
    if (!_resultReady) return false;
    _resultReady = false;
    return protocol::decodeResult(_resultPayload, out);
}

String ScanLink::statusText() {
    if (!wifiUp()) {
        switch (WiFi.status()) {
            case WL_NO_SSID_AVAIL: return String("SSID not found");
            case WL_WRONG_PASSWORD: return String("wrong password");
            case WL_CONNECT_FAILED: return String("connect failed");
            case WL_CONNECTION_LOST: return String("link lost");
            default: return String("connecting");
        }
    }
    if (!online()) return String("broker unreachable");
    return WiFi.localIP().toString();
}

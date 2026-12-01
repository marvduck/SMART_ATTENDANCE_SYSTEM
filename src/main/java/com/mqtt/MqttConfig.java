package com.mqtt;

import com.config.AppConfig;

public final class MqttConfig {

    private MqttConfig() {}

    public static String host()      { return AppConfig.get("mqtt.host", "127.0.0.1"); }
    public static int    port()      { return AppConfig.getInt("mqtt.port", 1883); }
    public static String topic()     { return AppConfig.get("mqtt.topic", "attendance/scan"); }
    public static String clientId()  { return AppConfig.get("mqtt.client.id", "smart-attendance"); }
}

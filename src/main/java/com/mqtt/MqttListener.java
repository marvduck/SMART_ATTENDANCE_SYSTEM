package com.mqtt;

import com.hivemq.client.mqtt.MqttClient;
import com.hivemq.client.mqtt.MqttClientState;
import com.hivemq.client.mqtt.datatypes.MqttQos;
import com.hivemq.client.mqtt.mqtt5.Mqtt5AsyncClient;
import com.hivemq.client.mqtt.mqtt5.message.publish.Mqtt5Publish;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;

public final class MqttListener {

    private static final List<ScanListener> listeners = new CopyOnWriteArrayList<>();
    private static final AtomicBoolean started = new AtomicBoolean(false);
    private static volatile Mqtt5AsyncClient client;

    private MqttListener() {}

    public static void start() {
        if (!started.compareAndSet(false, true)) return;
        client = MqttClient.builder()
                .useMqttVersion5()
                .identifier(MqttConfig.clientId())
                .serverHost(MqttConfig.host())
                .serverPort(MqttConfig.port())
                .buildAsync();
        client.connectWith()
                .cleanStart(true)
                .keepAlive(60)
                .send()
                .whenComplete((connAck, ex) -> {
                    if (ex != null) { started.set(false); return; }
                    subscribe();
                });
    }

    public static void stop() {
        if (!started.compareAndSet(true, false)) return;
        Mqtt5AsyncClient c = client;
        client = null;
        if (c != null && c.getState() != MqttClientState.DISCONNECTED) c.disconnect();
    }

    public static boolean isConnected() {
        Mqtt5AsyncClient c = client;
        return c != null && c.getState() == MqttClientState.CONNECTED;
    }

    public static void addListener(ScanListener l)    { listeners.add(l); }
    public static void removeListener(ScanListener l) { listeners.remove(l); }

    public static CompletableFuture<Void> publish(String topic, String payload) {
        Mqtt5AsyncClient c = client;
        if (c == null || c.getState() != MqttClientState.CONNECTED)
            return CompletableFuture.failedFuture(new IllegalStateException("MQTT client is not connected"));
        return c.publish(Mqtt5Publish.builder()
                .topic(topic)
                .payload(payload.getBytes(StandardCharsets.UTF_8))
                .qos(MqttQos.AT_LEAST_ONCE)
                .build()).thenAccept(v -> {});
    }

    private static void subscribe() {
        Mqtt5AsyncClient c = client;
        if (c == null) return;
        c.subscribeWith()
                .topicFilter(MqttConfig.topic())
                .qos(MqttQos.AT_LEAST_ONCE)
                .callback(publish -> {
                    String uid = new String(publish.getPayloadAsBytes(), StandardCharsets.UTF_8).trim();
                    if (!uid.isEmpty()) listeners.forEach(l -> l.onScan(uid));
                })
                .send();
    }
}

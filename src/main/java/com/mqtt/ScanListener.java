package com.mqtt;

@FunctionalInterface
public interface ScanListener {
    /** Called on a non-EDT thread for every card UID received on the scan topic. */
    void onScan(String cardUid);
}

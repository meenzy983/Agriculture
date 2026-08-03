package com.greenhouse.service;

public interface DeviceDataIngestService {

    void ingest(String topic, String payload);
}

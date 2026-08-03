package com.greenhouse.service;

import com.greenhouse.common.result.Result;
import com.greenhouse.dto.request.DeviceBindRequest;
import com.greenhouse.dto.response.DeviceListItemResponse;

import java.util.List;
import java.util.Map;

public interface DeviceBindService {

    Result<Map<String, String>> bindDevice(DeviceBindRequest request);

    String resolveDeviceName(String greenhouseId);

    Result<List<DeviceListItemResponse>> listDevices(String greenhouseId);

    Result<String> getGreenhouseIdByDeviceId(String deviceId);

    String queryGreenhouseId(String deviceId);

    Result<String> unbindDevice(String deviceId);
}

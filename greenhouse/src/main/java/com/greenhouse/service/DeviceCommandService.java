package com.greenhouse.service;

import java.util.Map;

public interface DeviceCommandService {

    Map<String, Object> buildAndSendCommand(String greenhouseId, String device, Boolean turnOn);
}

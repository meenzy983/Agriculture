package com.greenhouse.service;

import com.greenhouse.entity.Warning;

public interface AlertNotificationService {

    void sendAlertNotifications(Warning warning);
}

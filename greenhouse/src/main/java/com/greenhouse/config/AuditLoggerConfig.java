package com.greenhouse.config;

import com.greenhouse.util.AuditLogger;
import com.greenhouse.mapper.AuditLogMapper;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AuditLoggerConfig {

    @Autowired
    private AuditLogMapper auditLogMapper;

    @PostConstruct
    public void init() {
        AuditLogger.setMapper(auditLogMapper);
    }
}

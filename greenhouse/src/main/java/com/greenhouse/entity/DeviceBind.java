package com.greenhouse.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("device_bind")
public class DeviceBind {
    @TableId
    private String deviceId;       // 设备唯一标识
    private String greenhouseId;   // 所属大棚ID
    private String deviceType;     // 设备类型：sensor 或 actuator
    private String name;           // 设备显示名称
    private LocalDateTime createTime;
}
package com.greenhouse.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("device_data")
public class DeviceData {
    @TableId
    private Long id;

    @TableField("greenhouse_id")
    private String greenhouseId;

    @TableField("device_name")
    private String deviceName;

    private String content;

    @TableField("received_time")
    private LocalDateTime receivedTime;
}

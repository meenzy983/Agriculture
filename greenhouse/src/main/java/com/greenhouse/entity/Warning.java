package com.greenhouse.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("warning")
public class Warning {
    @TableId
    private Long id;

    @TableField("device_name")
    private String deviceName;

    private String content;
    private LocalDateTime time;
    private String status;         // active / acknowledged / resolved
    private LocalDateTime resolvedTime;
}

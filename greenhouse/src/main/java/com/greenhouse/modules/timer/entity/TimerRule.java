package com.greenhouse.modules.timer.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 定时控制规则实体。
 */
@Data
@TableName("timer_rule")
public class TimerRule {

    @TableId(value = "timer_id", type = IdType.INPUT)
    private String timerId;

    @TableField("greenhouse_id")
    private String greenhouseId;

    @TableField("rule_name")
    private String ruleName;

    @TableField("cron_expression")
    private String cronExpression;

    @TableField("device_id")
    private String deviceId;

    @TableField("command")
    private String command;

    @TableField("enabled")
    private Integer enabled;

    @TableField("create_time")
    private LocalDateTime createTime;

    @TableField("update_time")
    private LocalDateTime updateTime;
}

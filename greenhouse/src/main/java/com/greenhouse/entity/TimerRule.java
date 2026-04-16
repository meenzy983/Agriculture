package com.greenhouse.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("timer_rules") // 对应数据库定时任务表
public class TimerRule {
    @TableId
    private String timerId;
    private String greenhouseId;
    private String device;
    private Boolean action;
    private String executeTime;
    private Boolean enable;
    private String description;
    private LocalDateTime createTime;
}
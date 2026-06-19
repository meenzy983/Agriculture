package com.greenhouse.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("notification_config")
public class NotificationConfig {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String type; // email, webhook
    private String target; // email address or webhook URL
    private Boolean enable;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}

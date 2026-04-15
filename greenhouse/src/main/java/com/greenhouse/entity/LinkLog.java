package com.greenhouse.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("link_log")
public class LinkLog {
    @TableId
    private String logId;
    private String linkageId;
    private String greenhouseId;
    private LocalDateTime triggerTime;
    private String triggerConditions;
    private String execAction;
    private String status;
    private String errorMsg;
}
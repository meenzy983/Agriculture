package com.greenhouse.modules.linkage.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 联动控制执行日志实体。
 */
@Data
@TableName("linkage_log")
public class LinkageLog {

    @TableId(value = "log_id", type = IdType.AUTO)
    private Long logId;

    @TableField("greenhouse_id")
    private String greenhouseId;

    @TableField("linkage_id")
    private String linkageId;

    @TableField("execute_result")
    private String executeResult;

    @TableField("message")
    private String message;

    @TableField("execute_time")
    private LocalDateTime executeTime;
}

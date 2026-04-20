package com.greenhouse.modules.linkage.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 联动控制规则实体。
 */
@Data
@TableName("linkage_rule")
public class LinkageRule {

    @TableId(value = "linkage_id", type = IdType.INPUT)
    private String linkageId;

    @TableField("greenhouse_id")
    private String greenhouseId;

    @TableField("linkage_name")
    private String linkageName;

    @TableField("condition")
    private String condition;

    @TableField("actions")
    private String actions;

    @TableField("enabled")
    private Integer enabled;

    @TableField("remark")
    private String remark;

    @TableField("create_time")
    private LocalDateTime createTime;

    @TableField("update_time")
    private LocalDateTime updateTime;
}

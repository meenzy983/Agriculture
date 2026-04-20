package com.greenhouse.modules.threshold.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 阈值告警规则实体。
 */
@Data
@TableName("threshold_rule")
public class ThresholdRule {

    @TableId(value = "rule_id", type = IdType.INPUT)
    private String ruleId;

    @TableField("greenhouse_id")
    private String greenhouseId;

    @TableField("indicator")
    private String indicator;

    @TableField("rule_name")
    private String ruleName;

    @TableField("min_value")
    private BigDecimal minValue;

    @TableField("max_value")
    private BigDecimal maxValue;

    @TableField("enabled")
    private Integer enabled;

    @TableField("remark")
    private String remark;

    @TableField("create_time")
    private LocalDateTime createTime;

    @TableField("update_time")
    private LocalDateTime updateTime;
}

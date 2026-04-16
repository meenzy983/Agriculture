package com.greenhouse.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("limit_rules")
public class LimitRule {
    @TableId
    private String ruleId;
    private String greenhouseId;
    private String indicator;
    private Double minValue;
    private Double maxValue;
    private Boolean enable;
    private LocalDateTime updateTime;
}
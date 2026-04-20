package com.greenhouse.modules.linkage.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 联动控制规则返回对象。
 * condition/actions 在返回前会由 JSON 字符串转换为对象。
 */
@Data
public class LinkageRuleVO {

    private String linkageId;
    private String greenhouseId;
    private String linkageName;
    private Object condition;
    private Object actions;
    private Integer enabled;
    private String remark;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}

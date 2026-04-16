package com.greenhouse.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("link_rules")
public class LinkRule {
    @TableId
    private String linkageId;
    private String greenhouseId;

    // 数据库中存放 JSON 字符串
    private String conditionData;
    private String actionsData;

    private Boolean enable;
    private String description;
    private LocalDateTime createTime;
}
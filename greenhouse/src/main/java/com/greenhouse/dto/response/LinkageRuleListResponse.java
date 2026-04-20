package com.greenhouse.dto.response;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class LinkageRuleListResponse {

    private String linkageId;
    private String greenhouseId;
    private Object condition;
    private Object actions;
    private Boolean enable;
    private String description;
    private LocalDateTime createTime;
}

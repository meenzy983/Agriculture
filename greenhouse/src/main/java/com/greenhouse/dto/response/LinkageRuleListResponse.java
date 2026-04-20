package com.greenhouse.dto.response;

import lombok.Data;

@Data
public class LinkageRuleListResponse {

    private String linkageId;
    private String greenhouseId;
    private String greenhouseName;
    private Object condition;
    private Object actions;
    private Boolean enable;
    private String description;
    private String createTime;
}

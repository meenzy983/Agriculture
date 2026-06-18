package com.greenhouse.dto.request;

import lombok.Data;

import jakarta.validation.constraints.NotBlank;

@Data
public class LinkageDeleteRequest {

    @NotBlank(message = "linkageId不能为空")
    private String linkageId;
}

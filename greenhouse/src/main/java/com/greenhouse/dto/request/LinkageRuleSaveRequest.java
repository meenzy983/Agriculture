package com.greenhouse.dto.request;

import lombok.Data;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.Map;

@Data
public class LinkageRuleSaveRequest {
    private String linkageId;

    @NotBlank(message = "大棚ID不能为空")
    private String greenhouseId;

    @NotNull(message = "触发条件不能为空")
    private Map<String, Object> condition; // 包含 logic 和 items

    @NotNull(message = "执行动作不能为空")
    private List<Map<String, Object>> actions;

    @NotNull(message = "启用状态不能为空")
    private Boolean enable;

    private String description;
}
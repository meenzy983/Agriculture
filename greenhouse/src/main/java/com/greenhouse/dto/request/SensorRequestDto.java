package com.greenhouse.dto.request;

import com.fasterxml.jackson.annotation.JsonAlias;
import lombok.Data;

@Data
public class SensorRequestDto {
    private String action;

    @JsonAlias("frontend_id")
    private String frontendId;

    private String greenhouseId;
}

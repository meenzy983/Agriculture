package com.greenhouse.service;

import com.greenhouse.dto.response.GreenhouseOverviewResponse;

import java.util.List;

public interface GreenhouseOverviewService {

    List<GreenhouseOverviewResponse> getOverview();
}

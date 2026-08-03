package com.greenhouse.service;

import com.greenhouse.common.result.Result;
import com.greenhouse.dto.request.LinkageRuleSaveRequest;
import com.greenhouse.dto.response.LinkageRuleListResponse;
import com.greenhouse.entity.LinkLog;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public interface LinkageRuleService {

    Result<Map<String, Object>> saveOrUpdateRule(LinkageRuleSaveRequest request);

    List<LinkLog> listLinkLogs(String greenhouseId, LocalDateTime startTime,
                               LocalDateTime endTime, String linkageId);

    List<LinkageRuleListResponse> listLinkageRules(String greenhouseId);

    boolean deleteLinkageRule(String linkageId);
}

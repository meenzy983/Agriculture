package com.greenhouse.service.impl;
import com.greenhouse.service.LinkageRuleService;

import com.alibaba.fastjson2.JSON;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.greenhouse.common.result.Result;
import com.greenhouse.dto.request.LinkageRuleSaveRequest;
import com.greenhouse.dto.response.LinkageRuleListResponse;
import com.greenhouse.entity.LinkLog;
import com.greenhouse.entity.LinkRule;
import com.greenhouse.mapper.LinkLogMapper;
import com.greenhouse.mapper.LinkRulesMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
public class LinkageRuleServiceImpl implements LinkageRuleService {

    @Autowired
    private LinkRulesMapper linkRulesMapper;

    @Autowired
    private LinkLogMapper linkLogMapper;

    @Override
    public Result<Map<String, Object>> saveOrUpdateRule(LinkageRuleSaveRequest request) {
        LinkRule rule = new LinkRule();
        rule.setGreenhouseId(request.getGreenhouseId());
        rule.setConditionData(JSON.toJSONString(request.getCondition()));
        rule.setActionsData(JSON.toJSONString(request.getActions()));
        rule.setEnable(request.getEnable());
        rule.setDescription(request.getDescription());

        String currentId = request.getLinkageId();
        if (!StringUtils.hasText(currentId)) {
            currentId = "link_" + UUID.randomUUID().toString().substring(0, 8);
            rule.setLinkageId(currentId);
            rule.setCreateTime(LocalDateTime.now());
            linkRulesMapper.insert(rule);
        } else {
            rule.setLinkageId(currentId);
            linkRulesMapper.updateById(rule);
            rule = linkRulesMapper.selectById(currentId);
        }

        Map<String, Object> responseData = new HashMap<>();
        responseData.put("linkageId", currentId);
        responseData.put("greenhouseId", request.getGreenhouseId());
        responseData.put("condition", request.getCondition());
        responseData.put("actions", request.getActions());
        responseData.put("enable", request.getEnable());
        responseData.put("description", request.getDescription());
        responseData.put("createTime", rule.getCreateTime());

        return Result.success("联动规则保存成功", responseData);
    }

    /**
     * 使用 LambdaQueryWrapper.ge/le 查询联动日志。
     */
    @Override
    public List<LinkLog> listLinkLogs(String greenhouseId,
                                      LocalDateTime startTime,
                                      LocalDateTime endTime,
                                      String linkageId) {
        if (startTime == null || endTime == null) {
            throw new IllegalArgumentException("startTime和endTime不能为空");
        }
        if (startTime.isAfter(endTime)) {
            throw new IllegalArgumentException("startTime不能晚于endTime");
        }

        LambdaQueryWrapper<LinkLog> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(StringUtils.hasText(greenhouseId), LinkLog::getGreenhouseId, greenhouseId)
                .eq(StringUtils.hasText(linkageId), LinkLog::getLinkageId, linkageId)
                .ge(LinkLog::getTriggerTime, startTime)
                .le(LinkLog::getTriggerTime, endTime)
                .orderByDesc(LinkLog::getTriggerTime);

        List<LinkLog> logList = linkLogMapper.selectList(queryWrapper);
        return logList == null ? Collections.emptyList() : logList;
    }

    /**
     * 获取联动规则列表，并将数据库中的 JSON 字符串解析成对象返回。
     */
    @Override
    public List<LinkageRuleListResponse> listLinkageRules(String greenhouseId) {
        LambdaQueryWrapper<LinkRule> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(StringUtils.hasText(greenhouseId), LinkRule::getGreenhouseId, greenhouseId)
                .orderByDesc(LinkRule::getCreateTime);

        List<LinkRule> ruleList = linkRulesMapper.selectList(queryWrapper);
        if (ruleList == null || ruleList.isEmpty()) {
            return Collections.emptyList();
        }

        return ruleList.stream()
                .map(this::buildRuleResponse)
                .collect(Collectors.toList());
    }

    /**
     * 根据 linkageId 删除联动规则。
     */
    @Override
    public boolean deleteLinkageRule(String linkageId) {
        if (!StringUtils.hasText(linkageId)) {
            throw new IllegalArgumentException("linkageId不能为空");
        }

        LambdaQueryWrapper<LinkRule> deleteWrapper = new LambdaQueryWrapper<>();
        deleteWrapper.eq(LinkRule::getLinkageId, linkageId);
        return linkRulesMapper.delete(deleteWrapper) > 0;
    }

    private LinkageRuleListResponse buildRuleResponse(LinkRule rule) {
        LinkageRuleListResponse response = new LinkageRuleListResponse();
        response.setLinkageId(rule.getLinkageId());
        response.setGreenhouseId(rule.getGreenhouseId());
        response.setCondition(parseJsonField(rule.getConditionData()));
        response.setActions(parseJsonField(rule.getActionsData()));
        response.setEnable(rule.getEnable());
        response.setDescription(rule.getDescription());
        response.setCreateTime(rule.getCreateTime().toString());
        return response;
    }

    private Object parseJsonField(String jsonText) {
        if (!StringUtils.hasText(jsonText)) {
            return null;
        }

        try {
            return JSON.parse(jsonText);
        } catch (Exception ex) {
            log.warn("Failed to parse linkage JSON field, rawText={}", jsonText, ex);
            return jsonText;
        }
    }
}

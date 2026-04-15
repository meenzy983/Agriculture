package com.greenhouse.service.strategy;

import com.alibaba.fastjson2.JSON;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.greenhouse.common.result.Result;
import com.greenhouse.dto.request.LinkageRuleSaveRequest;
import com.greenhouse.entity.LinkLog;
import com.greenhouse.entity.LinkRule;
import com.greenhouse.mapper.LinkLogMapper;
import com.greenhouse.mapper.LinkRulesMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class LinkageRuleService {

    @Autowired
    private LinkRulesMapper linkRulesMapper;

    @Autowired
    private LinkLogMapper linkLogMapper;

    // --- 6.1 保存联动规则 ---
    public Result<Map<String, Object>> saveOrUpdateRule(LinkageRuleSaveRequest request) {
        LinkRule rule = new LinkRule();
        rule.setGreenhouseId(request.getGreenhouseId());

        // 将 Map/List 转为 JSON 字符串存入数据库
        rule.setConditionData(JSON.toJSONString(request.getCondition()));
        rule.setActionsData(JSON.toJSONString(request.getActions()));

        rule.setEnable(request.getEnable());
        rule.setDescription(request.getDescription());

        String currentId = request.getLinkageId();
        if (currentId == null || currentId.isEmpty()) {
            currentId = "link_" + UUID.randomUUID().toString().substring(0, 8);
            rule.setLinkageId(currentId);
            rule.setCreateTime(LocalDateTime.now());
            linkRulesMapper.insert(rule);
        } else {
            rule.setLinkageId(currentId);
            rule.setCreateTime(LocalDateTime.now());
            linkRulesMapper.updateById(rule);
        }

        // 构建按文档要求返回的 Data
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

    // --- 6.2 查询联动日志 ---
    public Result<List<LinkLog>> queryLogs(String greenhouseId, String startTime, String endTime, String linkageId) {
        QueryWrapper<LinkLog> queryWrapper = new QueryWrapper<>();

        // 日期格式化
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        LocalDateTime start = LocalDateTime.parse(startTime, formatter);
        LocalDateTime end = LocalDateTime.parse(endTime, formatter);

        queryWrapper.between("trigger_time", start, end);

        if (greenhouseId != null && !greenhouseId.isEmpty()) {
            queryWrapper.eq("greenhouse_id", greenhouseId);
        }
        if (linkageId != null && !linkageId.isEmpty()) {
            queryWrapper.eq("linkage_id", linkageId);
        }

        // 按触发时间倒序排列
        queryWrapper.orderByDesc("trigger_time");

        List<LinkLog> logs = linkLogMapper.selectList(queryWrapper);
        return Result.success("查询成功", logs);
    }
}
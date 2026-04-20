package com.greenhouse.modules.linkage.service.impl;

import com.alibaba.fastjson2.JSON;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.greenhouse.modules.linkage.entity.LinkageLog;
import com.greenhouse.modules.linkage.entity.LinkageRule;
import com.greenhouse.modules.linkage.mapper.LinkageLogMapper;
import com.greenhouse.modules.linkage.mapper.LinkageRuleMapper;
import com.greenhouse.modules.linkage.service.LinkageService;
import com.greenhouse.modules.linkage.vo.LinkageRuleVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 联动控制 Service 实现。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LinkageServiceImpl implements LinkageService {

    private final LinkageRuleMapper linkageRuleMapper;
    private final LinkageLogMapper linkageLogMapper;

    @Override
    public List<LinkageLog> listLogs(String greenhouseId, String linkageId, LocalDateTime startTime, LocalDateTime endTime) {
        if (startTime == null || endTime == null) {
            throw new IllegalArgumentException("startTime和endTime不能为空");
        }
        if (startTime.isAfter(endTime)) {
            throw new IllegalArgumentException("startTime不能晚于endTime");
        }

        LambdaQueryWrapper<LinkageLog> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(StringUtils.hasText(greenhouseId), LinkageLog::getGreenhouseId, greenhouseId)
                .eq(StringUtils.hasText(linkageId), LinkageLog::getLinkageId, linkageId)
                .ge(LinkageLog::getExecuteTime, startTime)
                .le(LinkageLog::getExecuteTime, endTime)
                .orderByDesc(LinkageLog::getExecuteTime);
        return linkageLogMapper.selectList(queryWrapper);
    }

    @Override
    public List<LinkageRuleVO> listRules(String greenhouseId) {
        LambdaQueryWrapper<LinkageRule> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(StringUtils.hasText(greenhouseId), LinkageRule::getGreenhouseId, greenhouseId)
                .orderByDesc(LinkageRule::getUpdateTime);

        List<LinkageRule> ruleList = linkageRuleMapper.selectList(queryWrapper);
        return ruleList.stream()
                .map(this::buildRuleVO)
                .collect(Collectors.toList());
    }

    @Override
    public boolean deleteRule(String linkageId) {
        if (!StringUtils.hasText(linkageId)) {
            throw new IllegalArgumentException("linkageId不能为空");
        }

        LambdaQueryWrapper<LinkageRule> deleteWrapper = new LambdaQueryWrapper<>();
        deleteWrapper.eq(LinkageRule::getLinkageId, linkageId);
        return linkageRuleMapper.delete(deleteWrapper) > 0;
    }

    private LinkageRuleVO buildRuleVO(LinkageRule rule) {
        LinkageRuleVO vo = new LinkageRuleVO();
        BeanUtils.copyProperties(rule, vo);
        vo.setCondition(parseJsonSafely(rule.getCondition()));
        vo.setActions(parseJsonSafely(rule.getActions()));
        return vo;
    }

    /**
     * 将数据库中的 JSON 字符串安全转换为对象。
     * 当字段为空时返回 null，当 JSON 非法时回退为原始字符串，避免整个接口失败。
     */
    private Object parseJsonSafely(String jsonText) {
        if (!StringUtils.hasText(jsonText)) {
            return null;
        }
        try {
            return JSON.parse(jsonText);
        } catch (Exception ex) {
            log.warn("解析联动规则 JSON 失败，原始内容：{}", jsonText, ex);
            return jsonText;
        }
    }
}

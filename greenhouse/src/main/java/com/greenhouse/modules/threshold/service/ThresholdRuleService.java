package com.greenhouse.modules.threshold.service;

import com.greenhouse.modules.threshold.entity.ThresholdRule;

import java.util.List;

/**
 * 阈值告警规则 Service。
 */
public interface ThresholdRuleService {

    /**
     * 查询阈值告警规则列表。
     *
     * @param greenhouseId 大棚 ID
     * @return 最新规则列表
     */
    List<ThresholdRule> listRules(String greenhouseId);

    /**
     * 删除阈值告警规则。
     *
     * @param ruleId 规则 ID
     * @return 是否删除成功
     */
    boolean deleteRule(String ruleId);
}

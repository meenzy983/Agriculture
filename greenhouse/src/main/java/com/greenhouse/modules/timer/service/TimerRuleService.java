package com.greenhouse.modules.timer.service;

import com.greenhouse.modules.timer.entity.TimerRule;

import java.util.List;

/**
 * 定时控制规则 Service。
 */
public interface TimerRuleService {

    /**
     * 查询定时控制规则列表。
     *
     * @param greenhouseId 大棚 ID
     * @return 规则列表
     */
    List<TimerRule> listRules(String greenhouseId);

    /**
     * 删除定时控制规则。
     *
     * @param timerId 定时规则 ID
     * @return 是否删除成功
     */
    boolean deleteRule(String timerId);
}

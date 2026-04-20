package com.greenhouse.modules.timer.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.greenhouse.modules.timer.entity.TimerRule;
import com.greenhouse.modules.timer.mapper.TimerRuleMapper;
import com.greenhouse.modules.timer.service.TimerRuleService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 定时控制规则 Service 实现。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TimerRuleServiceImpl implements TimerRuleService {

    private final TimerRuleMapper timerRuleMapper;

    @Override
    public List<TimerRule> listRules(String greenhouseId) {
        LambdaQueryWrapper<TimerRule> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(StringUtils.hasText(greenhouseId), TimerRule::getGreenhouseId, greenhouseId)
                .orderByDesc(TimerRule::getUpdateTime);
        return timerRuleMapper.selectList(queryWrapper);
    }

    @Override
    public boolean deleteRule(String timerId) {
        if (!StringUtils.hasText(timerId)) {
            throw new IllegalArgumentException("timerId不能为空");
        }

        LambdaQueryWrapper<TimerRule> deleteWrapper = new LambdaQueryWrapper<>();
        deleteWrapper.eq(TimerRule::getTimerId, timerId);
        return timerRuleMapper.delete(deleteWrapper) > 0;
    }
}

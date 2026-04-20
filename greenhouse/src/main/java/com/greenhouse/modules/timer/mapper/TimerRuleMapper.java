package com.greenhouse.modules.timer.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.greenhouse.modules.timer.entity.TimerRule;
import org.apache.ibatis.annotations.Mapper;

/**
 * 定时控制规则 Mapper。
 */
@Mapper
public interface TimerRuleMapper extends BaseMapper<TimerRule> {
}

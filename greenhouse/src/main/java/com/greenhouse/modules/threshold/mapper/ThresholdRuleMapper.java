package com.greenhouse.modules.threshold.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.greenhouse.modules.threshold.entity.ThresholdRule;
import org.apache.ibatis.annotations.Mapper;

/**
 * 阈值告警规则 Mapper。
 */
@Mapper
public interface ThresholdRuleMapper extends BaseMapper<ThresholdRule> {
}

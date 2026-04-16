package com.greenhouse.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.greenhouse.entity.TimerRule;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface TimerRulesMapper extends BaseMapper<TimerRule> {
}
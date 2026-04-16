package com.greenhouse.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.greenhouse.entity.LimitRule;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface LimitRulesMapper extends BaseMapper<LimitRule> {
}
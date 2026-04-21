package com.greenhouse.mapper; // 请替换为你实际的包名

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.greenhouse.entity.FaceInfo;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface FaceInfoMapper extends BaseMapper<FaceInfo> {
    // 继承 BaseMapper 后，自带强大的单表增删改查功能
}
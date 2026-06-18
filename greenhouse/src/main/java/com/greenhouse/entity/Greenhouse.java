package com.greenhouse.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("greenhouse")
public class Greenhouse {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String greenhouseId;
    private String name;
}

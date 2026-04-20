package com.greenhouse.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("greenhouse")
public class Greenhouse {

    @TableId(value = "id")
    private Long id;

    @TableField("greenhouse_id")
    private String greenhouseId;

    @TableField("name")
    private String name;
}

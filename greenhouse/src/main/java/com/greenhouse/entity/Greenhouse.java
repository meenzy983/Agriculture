package com.greenhouse.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("greenhouse")
public class Greenhouse {
    @TableId(value = "id")
    private String deviceId;

    @TableField("greenhouse_id")
    private String greenhouseId;

    private String name;

}

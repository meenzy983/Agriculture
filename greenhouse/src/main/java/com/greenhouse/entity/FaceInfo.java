package com.greenhouse.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("face_info")
public class FaceInfo {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** AI引擎生成的人脸唯一标识 */
    private String faceId;

    /** 用户ID */
    private Long userId;

    /** 用户姓名/账号 */
    private String username;

    /** 年龄 */
    private Integer age;

    /** 人脸特征向量二进制 (可选，如果你存入的话) */
    private byte[] feature;

    /** 注册时间 */
    private LocalDateTime createTime;
}
package com.greenhouse.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("sys_user")
public class SysUser {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String username;
    private String email;
    private String password;
    private String nickname;
    private String role;
    private Integer isActive;
    private LocalDateTime scheduledTime;
    private Integer scheduledAction;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}

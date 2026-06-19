package com.greenhouse.auth;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.greenhouse.entity.SysUser;
import com.greenhouse.mapper.SysUserMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Component
public class ScheduledUserTask {

    @Autowired
    private SysUserMapper sysUserMapper;

    @Scheduled(fixedRate = 30_000)
    public void executeScheduledActions() {
        LocalDateTime now = LocalDateTime.now();
        LambdaQueryWrapper<SysUser> wrapper = new LambdaQueryWrapper<>();
        wrapper.isNotNull(SysUser::getScheduledTime);
        wrapper.le(SysUser::getScheduledTime, now);
        List<SysUser> users = sysUserMapper.selectList(wrapper);
        for (SysUser user : users) {
            try {
                if (user.getScheduledAction() != null) {
                    user.setIsActive(user.getScheduledAction());
                    log.info("定时任务执行: user={} isActive={}", user.getUsername(), user.getScheduledAction());
                }
                user.setScheduledTime(null);
                user.setScheduledAction(null);
                sysUserMapper.updateById(user);
            } catch (Exception e) {
                log.warn("定时任务执行失败: user={}, err={}", user.getUsername(), e.getMessage());
            }
        }
    }
}

package com.greenhouse.modules.linkage.service;

import com.greenhouse.modules.linkage.entity.LinkageLog;
import com.greenhouse.modules.linkage.vo.LinkageRuleVO;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 联动控制 Service。
 */
public interface LinkageService {

    /**
     * 查询联动控制执行日志。
     *
     * @param greenhouseId 大棚 ID
     * @param linkageId    联动规则 ID
     * @param startTime    开始时间
     * @param endTime      结束时间
     * @return 日志列表
     */
    List<LinkageLog> listLogs(String greenhouseId, String linkageId, LocalDateTime startTime, LocalDateTime endTime);

    /**
     * 获取联动控制规则列表。
     *
     * @param greenhouseId 大棚 ID
     * @return 联动规则列表
     */
    List<LinkageRuleVO> listRules(String greenhouseId);

    /**
     * 删除联动控制规则。
     *
     * @param linkageId 联动规则 ID
     * @return 是否删除成功
     */
    boolean deleteRule(String linkageId);
}

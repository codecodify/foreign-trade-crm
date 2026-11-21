package com.codecodify.crm.core.modules.customer.api.dto;

import java.time.Instant;

/**
 * 跨模块客户公司档案信息。
 *
 * @param id              客户 ID
 * @param name            客户公司名称
 * @param website         公司网址，可为空
 * @param domain          规范化主域名，可为空
 * @param countryCode     国家/地区代码（如 US、DE），可为空
 * @param level           客户等级（A / B / C / D / E）
 * @param stage           客户阶段（POTENTIAL / INQUIRY / SAMPLE / DEAL / REPURCHASE）
 * @param source          客户来源，可为空
 * @param tags            标签（逗号分隔），可为空
 * @param ownerUserId     当前负责人用户 ID，null 表示在公海
 * @param deptId          负责人所属部门 ID，公海或负责人未分配部门时为 null
 * @param dealStatus      是否已成交
 * @param lockStatus      是否已锁定
 * @param contactLastTime 最近跟进时间（UTC），可为空
 * @param contactNextTime 下次联系时间（UTC），可为空
 * @param remark          备注，可为空
 * @param createTime      创建时间（UTC）
 */
public record CustomerDto(
        long id,
        String name,
        String website,
        String domain,
        String countryCode,
        String level,
        String stage,
        String source,
        String tags,
        Long ownerUserId,
        Long deptId,
        boolean dealStatus,
        boolean lockStatus,
        Instant contactLastTime,
        Instant contactNextTime,
        String remark,
        Instant createTime) {
}

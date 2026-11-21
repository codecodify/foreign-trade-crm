package com.codecodify.crm.core.modules.customer.profile.application.dto;

import java.time.Instant;

/**
 * 客户只读详情与列表条目视图。
 */
public record CustomerView(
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
        Instant ownerTime,
        Long preOwnerUserId,
        Instant poolEnteredTime,
        String poolReason,
        long poolGroupId,
        boolean dealStatus,
        boolean lockStatus,
        Instant contactLastTime,
        Instant contactNextTime,
        String remark,
        Instant createTime,
        ContactView primaryContact,
        Integer myPermissionLevel) {

    /** 返回附加了主联系人与当前用户权限级别的客户视图副本。 */
    public CustomerView withPrimaryContactAndPermission(ContactView primary, Integer permissionLevel) {
        return new CustomerView(
                id, name, website, domain, countryCode, level, stage, source, tags,
                ownerUserId, deptId, ownerTime, preOwnerUserId, poolEnteredTime, poolReason,
                poolGroupId, dealStatus, lockStatus, contactLastTime, contactNextTime,
                remark, createTime, primary, permissionLevel
        );
    }
}

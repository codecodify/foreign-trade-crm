package com.codecodify.crm.core.modules.customer.profile.adapter.web.response;

import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerView;
import com.codecodify.crm.core.modules.customer.support.web.binding.CustomerHttpIds;

import java.time.Instant;

/**
 * 客户详情与列表条目响应 DTO，ID 使用十进制字符串输出。
 */
public record CustomerResponse(
        String id,
        String name,
        String website,
        String domain,
        String countryCode,
        String level,
        String stage,
        String source,
        String tags,
        String ownerUserId,
        String deptId,
        Instant ownerTime,
        String preOwnerUserId,
        Instant poolEnteredTime,
        String poolReason,
        String poolGroupId,
        boolean dealStatus,
        boolean lockStatus,
        Instant contactLastTime,
        Instant contactNextTime,
        String remark,
        Instant createTime,
        ContactResponse primaryContact,
        Integer myPermissionLevel) {

    public static CustomerResponse from(CustomerView view) {
        return new CustomerResponse(
                Long.toString(view.id()),
                view.name(),
                view.website(),
                view.domain(),
                view.countryCode(),
                view.level(),
                view.stage(),
                view.source(),
                view.tags(),
                CustomerHttpIds.format(view.ownerUserId()),
                CustomerHttpIds.format(view.deptId()),
                view.ownerTime(),
                CustomerHttpIds.format(view.preOwnerUserId()),
                view.poolEnteredTime(),
                view.poolReason(),
                Long.toString(view.poolGroupId()),
                view.dealStatus(),
                view.lockStatus(),
                view.contactLastTime(),
                view.contactNextTime(),
                view.remark(),
                view.createTime(),
                ContactResponse.from(view.primaryContact()),
                view.myPermissionLevel());
    }
}

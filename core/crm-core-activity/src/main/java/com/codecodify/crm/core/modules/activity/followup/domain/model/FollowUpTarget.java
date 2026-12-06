package com.codecodify.crm.core.modules.activity.followup.domain.model;

import com.codecodify.crm.core.common.error.InvalidParameterException;

/**
 * 跟进记录挂载目标值对象：统一封装 (bizType, bizId, customerId, contactId) 四元组及其关联校验规则。
 */
public record FollowUpTarget(
        FollowUpBizType bizType,
        long bizId,
        Long customerId,
        Long contactId) {

    public FollowUpTarget {
        if (bizType == null) {
            throw new InvalidParameterException("bizType 不能为空");
        }
        if (bizId <= 0L) {
            throw new InvalidParameterException("bizId 必须大于 0");
        }
        if (bizType == FollowUpBizType.CUSTOMER) {
            if (customerId != null && customerId != bizId) {
                throw new InvalidParameterException("客户跟进的 customerId 必须与 bizId 一致");
            }
            customerId = bizId;
        } else if (customerId != null && customerId <= 0L) {
            throw new InvalidParameterException("customerId 必须大于 0");
        }
        if (contactId != null) {
            if (contactId <= 0L) {
                throw new InvalidParameterException("contactId 必须大于 0");
            }
            if (customerId == null) {
                throw new InvalidParameterException("指定联系人时必须同时关联客户");
            }
        }
    }

    public FollowUpTarget withContactId(Long newContactId) {
        return new FollowUpTarget(bizType, bizId, customerId, newContactId);
    }
}

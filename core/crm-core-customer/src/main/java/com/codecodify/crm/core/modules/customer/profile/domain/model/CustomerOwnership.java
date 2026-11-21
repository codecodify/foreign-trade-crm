package com.codecodify.crm.core.modules.customer.profile.domain.model;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.customer.CustomerErrorCodes;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * 客户归属状态值对象：统一封装私海归属（负责人、所属部门、归属时刻）与公海状态（前任负责人、入池时刻、原因、公海分组）。
 * 将散落的 7 个归属与公海字段收敛为单一内聚状态对象，保证“私海必有负责人、公海无负责人与部门”的领域不变量。
 */
public record CustomerOwnership(
        Long ownerUserId,
        Long deptId,
        Instant ownerTime,
        Long preOwnerUserId,
        Instant poolEnteredTime,
        String poolReason,
        long poolGroupId) {

    public CustomerOwnership {
        if (ownerUserId != null && ownerUserId <= 0) {
            throw new InvalidParameterException("ownerUserId 必须大于 0");
        }
        if (ownerUserId == null && deptId != null) {
            throw new InvalidParameterException("公海客户不能保留 deptId");
        }
        ownerTime = truncateMillis(ownerTime);
        poolEnteredTime = truncateMillis(poolEnteredTime);
    }

    /** 构造新建私海客户的初始归属状态。 */
    public static CustomerOwnership newPrivate(long ownerUserId, Long deptId, Instant ownerTime) {
        if (ownerUserId <= 0) {
            throw new InvalidParameterException("ownerUserId 必须大于 0");
        }
        if (ownerTime == null) {
            throw new InvalidParameterException("ownerTime 不能为空");
        }
        return new CustomerOwnership(ownerUserId, deptId, ownerTime, null, null, null, 0L);
    }

    /** 是否处于私海（有明确负责人）。 */
    public boolean isPrivate() {
        return ownerUserId != null;
    }

    /** 是否处于公海（无当前负责人）。 */
    public boolean isInPool() {
        return ownerUserId == null;
    }

    /** 校验客户当前处于私海；若处于公海则抛出公海只读异常。 */
    public void assertInPrivatePool() {
        if (isInPool()) {
            throw new BusinessException(CustomerErrorCodes.CUSTOMER_IN_POOL_READ_ONLY);
        }
    }

    private static Instant truncateMillis(Instant instant) {
        return instant == null ? null : instant.truncatedTo(ChronoUnit.MILLIS);
    }
}

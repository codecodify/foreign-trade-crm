package com.codecodify.crm.core.modules.customer.profile.application.port;

import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerView;

import java.time.Instant;
import java.util.List;

/**
 * 客户公海与额度生命周期协作端口。
 * 由 pool 子域实现，使 profile 子域在不直接耦合 pool 实现类的前提下完成建档私海额度校验、
 * 建档归属流水记录以及超期自动回收触发。
 */
public interface CustomerPoolLifecyclePort {

    /** 建档前锁定公海策略并校验目标负责人的私海客户持有上限。 */
    void validateOwnerQuotaBeforeCreate(long ownerUserId);

    /** 客户建档成功后同事务记录 action_type = 1（建档）的归属变更流水。 */
    void recordCustomerCreated(long customerId, long ownerUserId, long operatorUserId, Instant now);

    /** 扫描并自动回收超期未跟进或未成交的私海客户进入公海。 */
    int recycleExpiredCustomers(int batchSize);

    /** 查询当前登录用户可见范围内即将自动回收进公海的预警私海客户列表。 */
    default List<CustomerView> listExpiringCustomers() {
        return List.of();
    }

    /** 查询指定员工当前仍可新建或领取的私海客户剩余名额。 */
    default int remainingPrivateQuota(long ownerUserId) {
        return Integer.MAX_VALUE;
    }
}

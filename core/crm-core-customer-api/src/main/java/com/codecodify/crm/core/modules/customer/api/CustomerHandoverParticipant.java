package com.codecodify.crm.core.modules.customer.api;

/**
 * 客户转移与合并时的跨模块下游同步扩展接口：
 * 下游模块（如商机 opportunity、订单 order）按需实现并注册为 Spring Bean，
 * 使客户模块在转移或合并事务内回调下游迁移归属，无需反向依赖下游业务模块。
 */
public interface CustomerHandoverParticipant {

    /** 标识本参与者负责的下游业务类型，如 "opportunity"、"order"。 */
    String bizType();

    /** 客户负责人转移且勾选了本业务类型时同事务回调。 */
    void onCustomerTransferred(long customerId, Long fromUserId, long toUserId, Long toDeptId);

    /** 重复客户合并时同事务将 sourceCustomerId 名下关联单据归并到 targetCustomerId。 */
    void onCustomerMerged(long sourceCustomerId, long targetCustomerId, Long targetOwnerUserId, Long targetDeptId);
}

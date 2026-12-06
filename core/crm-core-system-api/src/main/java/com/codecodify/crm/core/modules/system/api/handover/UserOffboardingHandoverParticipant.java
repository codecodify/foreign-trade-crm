package com.codecodify.crm.core.modules.system.api.handover;

/**
 * 员工离职工作交接跨模块扩展接口：
 * 各业务模块（客户、线索、询盘、待办任务）实现并注册为 Spring Bean，
 * 使系统管理域在离职交接事务内盘点与移交各模块在手业务资产，无需反向依赖业务模块。
 */
public interface UserOffboardingHandoverParticipant {

    /** 业务资产类型编码，例如 {@code "customer"}、{@code "lead"}、{@code "inquiry"}、{@code "activity_task"}。 */
    String bizType();

    /** 业务资产中文展示名称，用于交接弹窗预览与结果汇报。 */
    String displayName();

    /** 统计指定离职员工当前名下待交接的活跃业务资产条数。 */
    long countPendingAssets(long fromUserId);

    /** 在调用方事务内执行离职资产交接，并返回实际移交条数。 */
    UserOffboardingHandoverResult handover(UserOffboardingHandoverRequest request);
}

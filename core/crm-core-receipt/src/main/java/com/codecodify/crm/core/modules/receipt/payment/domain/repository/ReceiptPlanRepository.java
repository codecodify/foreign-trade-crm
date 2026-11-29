package com.codecodify.crm.core.modules.receipt.payment.domain.repository;

import com.codecodify.crm.core.modules.receipt.payment.domain.model.ReceiptPlan;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

/**
 * 外贸回款计划（{@link ReceiptPlan}）领域仓储接口。
 */
public interface ReceiptPlanRepository {

    /** 按主键加行锁（{@code SELECT ... FOR UPDATE}）加载未删除的回款计划聚合。 */
    Optional<ReceiptPlan> lockPlanById(long id);

    /** 插入新回款计划并返回生成的雪花主键 ID。 */
    long createPlan(ReceiptPlan plan, long operator, Instant now);

    /** 按回款计划聚合登记的变更集更新持久化行。 */
    boolean updatePlan(ReceiptPlan plan, long operator, Instant now);

    /**
     * 加锁汇总指定销售订单下全部未删除回款计划的计划金额之和（excludePlanId 非 null 时排除自身），
     * 供新建或修改回款计划时校验计划总额不超过订单总金额。
     */
    BigDecimal sumActivePlannedAmountByOrderForUpdate(long orderId, Long excludePlanId);

    /**
     * 客户转移时将该客户下原负责人尚未完成的回款计划（{@code status = 0}）批量移交给新负责人。
     */
    int transferPendingPlansByCustomer(
            long customerId,
            Long fromUserId,
            long toUserId,
            Long toDeptId,
            long operator,
            Instant now);

    /**
     * 重复客户合并时将被合并源客户名下的回款计划归并到保留主客户名下。
     */
    int rebindCustomerPlans(
            long sourceCustomerId,
            long targetCustomerId,
            Long targetOwnerUserId,
            Long targetDeptId,
            long operator,
            Instant now);

    /** 逻辑删除指定回款计划并写入审计字段。 */
    boolean deletePlan(long id, long operator, Instant now);
}

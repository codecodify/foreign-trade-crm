package com.codecodify.crm.core.modules.receipt.payment.domain.repository;

import com.codecodify.crm.core.modules.receipt.payment.domain.model.Receipt;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

/**
 * 外贸回款单（{@link Receipt}）领域仓储接口。
 */
public interface ReceiptRepository {

    /** 按主键加行锁（{@code SELECT ... FOR UPDATE}）加载未删除的回款单聚合。 */
    Optional<Receipt> lockById(long id);

    /** 插入新回款单并返回生成的雪花主键 ID。 */
    long create(Receipt receipt, long operator, Instant now);

    /** 按回款单聚合登记的变更集更新持久化行。 */
    boolean update(Receipt receipt, long operator, Instant now);

    /** 检查回款单编号在未删除范围内是否已存在（excludeId 非 null 时排除自身）。 */
    boolean existsByReceiptNo(String normalizedReceiptNo, Long excludeId);

    /**
     * 加锁汇总指定销售订单下全部未删除且非驳回（{@code status IN (0, 1, 2)}，即草稿 + 审批中 + 已通过）回款单的冲抵金额之和
     * （excludeReceiptId 非 null 时排除自身），用于防超收金额校验。
     */
    BigDecimal sumOccupiedReceiptAmountByOrderForUpdate(long orderId, Long excludeReceiptId);

    /**
     * 客户转移时将该客户下原负责人尚未审批通过（{@code status != 2}）的回款单批量移交给新负责人。
     */
    int transferUnapprovedReceiptsByCustomer(
            long customerId,
            Long fromUserId,
            long toUserId,
            Long toDeptId,
            long operator,
            Instant now);

    /**
     * 重复客户合并时将被合并源客户名下的回款单归并到保留主客户名下。
     */
    int rebindCustomerReceipts(
            long sourceCustomerId,
            long targetCustomerId,
            Long targetOwnerUserId,
            Long targetDeptId,
            long operator,
            Instant now);

    /** 逻辑删除指定回款单并写入审计字段。 */
    boolean delete(long id, long operator, Instant now);
}

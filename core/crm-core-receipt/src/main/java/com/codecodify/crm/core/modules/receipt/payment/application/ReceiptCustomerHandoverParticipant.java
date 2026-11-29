package com.codecodify.crm.core.modules.receipt.payment.application;

import com.codecodify.crm.core.modules.customer.api.CustomerHandoverParticipant;
import com.codecodify.crm.core.modules.receipt.payment.domain.repository.ReceiptPlanRepository;
import com.codecodify.crm.core.modules.receipt.payment.domain.repository.ReceiptRepository;
import com.codecodify.crm.core.modules.receipt.support.audit.ReceiptAuditOperatorResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;

/**
 * 客户转移与合并时的回款计划及回款单级联同步参与者（包内可见，对齐业务规则手册 §3.10）：
 * <ul>
 *     <li>客户负责人转移且勾选了 {@code "receipt"} 时：同事务移交该客户名下原负责人尚未完成的回款计划与尚未审批通过的回款单</li>
 *     <li>重复客户合并时：同事务将被合并源客户名下的回款计划与回款单归并到保留主客户名下</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
class ReceiptCustomerHandoverParticipant implements CustomerHandoverParticipant {

    private final ReceiptPlanRepository planRepository;
    private final ReceiptRepository receiptRepository;
    private final ReceiptAuditOperatorResolver operatorResolver;
    private final Clock clock;

    @Override
    public String bizType() {
        return ReceiptAccessAuthorizer.BIZ_TYPE_RECEIPT;
    }

    @Override
    public void onCustomerTransferred(long customerId, Long fromUserId, long toUserId, Long toDeptId) {
        long operator = operatorResolver.resolve();
        Instant now = clock.instant();
        planRepository.transferPendingPlansByCustomer(
                customerId, fromUserId, toUserId, toDeptId, operator, now);
        receiptRepository.transferUnapprovedReceiptsByCustomer(
                customerId, fromUserId, toUserId, toDeptId, operator, now);
    }

    @Override
    public void onCustomerMerged(
            long sourceCustomerId,
            long targetCustomerId,
            Long targetOwnerUserId,
            Long targetDeptId) {
        long operator = operatorResolver.resolve();
        Instant now = clock.instant();
        planRepository.rebindCustomerPlans(
                sourceCustomerId, targetCustomerId, targetOwnerUserId, targetDeptId, operator, now);
        receiptRepository.rebindCustomerReceipts(
                sourceCustomerId, targetCustomerId, targetOwnerUserId, targetDeptId, operator, now);
    }
}

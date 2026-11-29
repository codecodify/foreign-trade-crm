package com.codecodify.crm.core.modules.receipt.domain;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.receipt.ReceiptErrorCodes;
import com.codecodify.crm.core.modules.receipt.payment.domain.model.Receipt;
import com.codecodify.crm.core.modules.receipt.payment.domain.model.ReceiptAmounts;
import com.codecodify.crm.core.modules.receipt.payment.domain.model.ReceiptPaymentMethod;
import com.codecodify.crm.core.modules.receipt.payment.domain.model.ReceiptPaymentType;
import com.codecodify.crm.core.modules.receipt.payment.domain.model.ReceiptPlan;
import com.codecodify.crm.core.modules.receipt.payment.domain.model.ReceiptPlanStatus;
import com.codecodify.crm.core.modules.receipt.payment.domain.model.ReceiptStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * {@link Receipt}、{@link ReceiptPlan} 与 {@link ReceiptAmounts} 领域模型单元测试。
 */
class ReceiptDomainTest {

    private static final Instant NOW = Instant.parse("2026-11-29T12:00:00Z");

    @Test
    void receiptAmountsCalculatesNetReceivedAmountAndRejectsExcessiveBankFee() {
        ReceiptAmounts amounts = ReceiptAmounts.of(
                "usd", new BigDecimal("7.210000"), new BigDecimal("3000.00"), new BigDecimal("25.00"));
        assertThat(amounts.currency()).isEqualTo("USD");
        assertThat(amounts.amount()).isEqualByComparingTo("3000.0000");
        assertThat(amounts.bankFeeAmount()).isEqualByComparingTo("25.0000");
        assertThat(amounts.netReceivedAmount()).isEqualByComparingTo("2975.0000");

        assertThatThrownBy(() -> ReceiptAmounts.of(
                "USD", new BigDecimal("7.210000"), new BigDecimal("100.00"), new BigDecimal("100.00")))
                .isInstanceOf(InvalidParameterException.class);
    }

    @Test
    void receiptPlanAllowsOnlyOneBoundReceiptAndCompletesUponApproval() {
        ReceiptPlan draftPlan = ReceiptPlan.create(
                500L, 9901L, 1, ReceiptPaymentType.DEPOSIT, "USD",
                new BigDecimal("1800.00"), LocalDate.of(2026, 12, 5), 3, 10L, 100L, "30% 定金");
        ReceiptPlan plan = ReceiptPlan.restore(
                8801L, draftPlan.customerId(), draftPlan.orderId(), draftPlan.periodNo(),
                draftPlan.paymentType(), draftPlan.currency(), draftPlan.plannedAmount(),
                draftPlan.plannedDate(), draftPlan.remindDays(), null,
                draftPlan.status(), draftPlan.ownerUserId(), draftPlan.deptId(), draftPlan.remark());

        plan.bindReceipt(7701L);
        assertThat(plan.receiptId()).isEqualTo(7701L);

        // 绑定 7701L 后尝试再绑定另一笔回款 7702L，报错 1011001009
        assertThatThrownBy(() -> plan.bindReceipt(7702L))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(ReceiptErrorCodes.RECEIPT_PLAN_ALREADY_BOUND);
        assertThatThrownBy(plan::assertDeletable)
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(ReceiptErrorCodes.RECEIPT_PLAN_ALREADY_BOUND);

        // 回款单驳回解绑后恢复可重新绑定
        plan.unbindReceipt();
        assertThat(plan.receiptId()).isNull();
        plan.bindReceipt(7702L);
        plan.markCompleted(7702L);
        assertThat(plan.status()).isEqualTo(ReceiptPlanStatus.COMPLETED);
    }

    @Test
    void approvedReceiptBecomesImmutableAgainstEditWithdrawOrDelete() {
        ReceiptAmounts amounts = ReceiptAmounts.of(
                "USD", new BigDecimal("7.210000"), new BigDecimal("1800.00"), new BigDecimal("20.00"));
        Receipt draft = Receipt.createDraft(
                "rc-2026-001", 500L, 9901L, 8801L, ReceiptPaymentType.DEPOSIT, ReceiptPaymentMethod.TT,
                amounts, LocalDate.of(2026, 11, 29), "SWIFTTX001", 10L, 100L, "首笔定金到账");
        Receipt receipt = Receipt.restore(
                7701L, draft.receiptNo(), draft.customerId(), draft.orderId(), draft.planId(),
                draft.paymentType(), draft.paymentMethod(), draft.amounts(), draft.receiptDate(),
                draft.bankReference(), draft.status(), null, null, null,
                draft.ownerUserId(), draft.deptId(), draft.remark());

        receipt.submit();
        assertThat(receipt.status()).isEqualTo(ReceiptStatus.PENDING_APPROVAL);

        receipt.approve(5L, NOW);
        assertThat(receipt.status()).isEqualTo(ReceiptStatus.APPROVED);

        assertThatThrownBy(() -> receipt.updateDraftOrRejected(
                8801L, ReceiptPaymentType.DEPOSIT, ReceiptPaymentMethod.TT,
                amounts, LocalDate.of(2026, 11, 29), "SWIFTTX002", "企图篡改已审批回款"))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(ReceiptErrorCodes.RECEIPT_APPROVED_IMMUTABLE);
        assertThatThrownBy(receipt::withdrawToDraft)
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(ReceiptErrorCodes.RECEIPT_APPROVED_IMMUTABLE);
        assertThatThrownBy(() -> receipt.status().assertDeletable())
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(ReceiptErrorCodes.RECEIPT_APPROVED_IMMUTABLE);
    }
}

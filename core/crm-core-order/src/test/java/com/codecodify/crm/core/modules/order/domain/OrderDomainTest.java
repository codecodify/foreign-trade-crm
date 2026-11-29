package com.codecodify.crm.core.modules.order.domain;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.order.OrderErrorCodes;
import com.codecodify.crm.core.modules.order.contract.domain.model.Order;
import com.codecodify.crm.core.modules.order.contract.domain.model.OrderApprovalStatus;
import com.codecodify.crm.core.modules.order.contract.domain.model.OrderFulfillmentStatus;
import com.codecodify.crm.core.modules.order.contract.domain.model.OrderIncoterm;
import com.codecodify.crm.core.modules.order.contract.domain.model.OrderItem;
import com.codecodify.crm.core.modules.order.contract.domain.model.OrderItems;
import com.codecodify.crm.core.modules.order.contract.domain.model.OrderOwnership;
import com.codecodify.crm.core.modules.order.contract.domain.model.OrderTermsAndPricing;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * {@link Order} 聚合根、双状态机、确认锁定保护与 {@link OrderItems} 领域集合单元测试。
 */
class OrderDomainTest {

    private static final Instant NOW = Instant.parse("2026-11-29T12:00:00Z");

    @Test
    void orderItemsRejectsDuplicateProductsAndSumsTotalAmount() {
        OrderItem item1 = OrderItem.of(101L, "SKU-1", "光伏板", "PCS", 100, new BigDecimal("60.00"), null);
        OrderItem item2 = OrderItem.of(102L, "SKU-2", "逆变器", "PCS", 10, new BigDecimal("250.00"), null);

        OrderItems items = OrderItems.of(List.of(item1, item2));
        assertThat(items.itemsTotalAmount()).isEqualByComparingTo("8500.0000");

        assertThatThrownBy(() -> OrderItems.of(List.of(item1,
                OrderItem.of(101L, "SKU-1", "光伏板", "PCS", 50, new BigDecimal("60.00"), null))))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(OrderErrorCodes.ORDER_ITEM_DUPLICATE_PRODUCT);
    }

    @Test
    void orderLifecycleEnforcesApprovalConfirmLockAndFulfillmentMatrix() {
        OrderTermsAndPricing pricing = new OrderTermsAndPricing(
                "USD", new BigDecimal("7.185000"), OrderIncoterm.CIF, "30% T/T, 70% before shipment",
                LocalDate.of(2026, 11, 29), LocalDate.of(2026, 12, 25),
                new BigDecimal("0.00"), new BigDecimal("200.0000"), new BigDecimal("50.0000"),
                new BigDecimal("6000.0000"), new BigDecimal("6250.0000"));
        OrderOwnership ownership = OrderOwnership.of(10L, 100L, null, null);

        Order draft = Order.createDraft(
                "so-2026-001", "荷兰鹿特丹 100 件光伏板合同", 500L, 900L, 980L, 600L,
                pricing, ownership, "CIF Rotterdam");
        Order order = Order.restore(
                1001L, draft.orderNo(), draft.title(), draft.customerId(), draft.opportunityId(),
                draft.quotationId(), draft.contactId(), draft.termsAndPricing(),
                draft.approvalStatus(), draft.fulfillmentStatus(), draft.locked(),
                null, null, null, null, null, null, null, draft.ownership(), draft.remark());

        // 未审批通过前禁止确认锁定
        assertThatThrownBy(() -> order.confirmAndLock(NOW))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(OrderErrorCodes.ORDER_NOT_APPROVED_CANNOT_OPERATE);

        // 提交 → 驳回（无原因报错）→ 填写原因驳回 → 修改自动回草稿 → 再次提交 → 审批通过
        order.submit();
        assertThat(order.approvalStatus()).isEqualTo(OrderApprovalStatus.PENDING_APPROVAL);

        assertThatThrownBy(() -> order.reject(2L, "  ", NOW))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(OrderErrorCodes.ORDER_REJECT_REASON_REQUIRED);

        order.reject(2L, "付款条件需改为 50% 预付", NOW);
        assertThat(order.approvalStatus()).isEqualTo(OrderApprovalStatus.REJECTED);

        order.updateDraftOrRejected("更新后合同", 900L, 980L, 600L, pricing, "50% T/T");
        assertThat(order.approvalStatus()).isEqualTo(OrderApprovalStatus.DRAFT);

        order.submit();
        order.approve(2L, NOW);
        assertThat(order.approvalStatus()).isEqualTo(OrderApprovalStatus.APPROVED);

        // 确认并锁定后，严禁再编辑、撤回或删除
        order.confirmAndLock(NOW);
        assertThat(order.locked()).isTrue();
        assertThat(order.fulfillmentStatus()).isEqualTo(OrderFulfillmentStatus.CONFIRMED);

        assertThatThrownBy(() -> order.updateDraftOrRejected("企图改已锁定订单", 900L, 980L, 600L, pricing, null))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(OrderErrorCodes.ORDER_LOCKED_IMMUTABLE);
        assertThatThrownBy(order::withdrawToDraft)
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(OrderErrorCodes.ORDER_LOCKED_IMMUTABLE);
        assertThatThrownBy(order::assertDeletable)
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(OrderErrorCodes.ORDER_LOCKED_IMMUTABLE);

        // 履约状态矩阵：CONFIRMED 不能直接跳到 SHIPPED；按 CONFIRMED -> IN_PRODUCTION -> READY_TO_SHIP -> SHIPPED -> COMPLETED 推进
        assertThatThrownBy(() -> order.advanceFulfillmentStatus(OrderFulfillmentStatus.SHIPPED, NOW))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(OrderErrorCodes.ORDER_INVALID_FULFILLMENT_TRANSITION);

        order.advanceFulfillmentStatus(OrderFulfillmentStatus.IN_PRODUCTION, NOW);
        order.advanceFulfillmentStatus(OrderFulfillmentStatus.READY_TO_SHIP, NOW);
        order.advanceFulfillmentStatus(OrderFulfillmentStatus.SHIPPED, NOW);
        order.advanceFulfillmentStatus(OrderFulfillmentStatus.COMPLETED, NOW);
        assertThat(order.fulfillmentStatus()).isEqualTo(OrderFulfillmentStatus.COMPLETED);
        assertThat(order.completeTime()).isEqualTo(NOW);
    }
}

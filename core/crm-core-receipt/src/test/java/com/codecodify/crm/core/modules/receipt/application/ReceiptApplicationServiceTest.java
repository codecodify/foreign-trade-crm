package com.codecodify.crm.core.modules.receipt.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.customer.api.CustomerApi;
import com.codecodify.crm.core.modules.customer.api.dto.CustomerDto;
import com.codecodify.crm.core.modules.order.api.OrderApi;
import com.codecodify.crm.core.modules.order.api.dto.OrderDto;
import com.codecodify.crm.core.modules.receipt.ReceiptErrorCodes;
import com.codecodify.crm.core.modules.receipt.payment.application.ReceiptApplicationService;
import com.codecodify.crm.core.modules.receipt.payment.application.dto.ReceiptCreateCommand;
import com.codecodify.crm.core.modules.receipt.payment.application.dto.ReceiptView;
import com.codecodify.crm.core.modules.receipt.payment.application.port.ReceiptQueryPort;
import com.codecodify.crm.core.modules.receipt.payment.domain.model.Receipt;
import com.codecodify.crm.core.modules.receipt.payment.domain.model.ReceiptAmounts;
import com.codecodify.crm.core.modules.receipt.payment.domain.model.ReceiptPaymentMethod;
import com.codecodify.crm.core.modules.receipt.payment.domain.model.ReceiptPaymentType;
import com.codecodify.crm.core.modules.receipt.payment.domain.model.ReceiptPlan;
import com.codecodify.crm.core.modules.receipt.payment.domain.model.ReceiptPlanStatus;
import com.codecodify.crm.core.modules.receipt.payment.domain.model.ReceiptStatus;
import com.codecodify.crm.core.modules.receipt.payment.domain.repository.ReceiptPlanRepository;
import com.codecodify.crm.core.modules.receipt.payment.domain.repository.ReceiptRepository;
import com.codecodify.crm.core.modules.receipt.support.audit.ReceiptAuditOperatorResolver;
import com.codecodify.crm.core.modules.receipt.support.transaction.ReceiptWriteTransactions;
import com.codecodify.crm.core.modules.system.api.auth.CurrentUserAccessor;
import com.codecodify.crm.core.modules.system.api.auth.LoginUser;
import com.codecodify.crm.core.modules.system.api.datapermission.DataPermissionApi;
import com.codecodify.crm.core.modules.system.api.dept.DeptApi;
import com.codecodify.crm.core.modules.system.api.dept.DeptDto;
import com.codecodify.crm.core.modules.system.api.user.UserApi;
import com.codecodify.crm.core.modules.system.api.user.UserDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.lang.reflect.Constructor;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link ReceiptApplicationService} 写回款前锁订单行、防超收硬校验与回款审批联动计划完成单元测试。
 */
class ReceiptApplicationServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-29T12:00:00Z");

    private final ReceiptPlanRepository planRepository = mock(ReceiptPlanRepository.class);
    private final ReceiptRepository receiptRepository = mock(ReceiptRepository.class);
    private final ReceiptQueryPort receiptQueries = mock(ReceiptQueryPort.class);
    private final CustomerApi customerApi = mock(CustomerApi.class);
    private final OrderApi orderApi = mock(OrderApi.class);
    private final UserApi userApi = mock(UserApi.class);
    private final DeptApi deptApi = mock(DeptApi.class);
    private final CurrentUserAccessor currentUserAccessor = mock(CurrentUserAccessor.class);
    private final DataPermissionApi dataPermissionApi = mock(DataPermissionApi.class);
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    private ReceiptApplicationService receiptService;

    @BeforeEach
    void setUp() throws Exception {
        PlatformTransactionManager tm = mock(PlatformTransactionManager.class);
        when(tm.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        var writeTransactions = new ReceiptWriteTransactions(tm);
        ReceiptAuditOperatorResolver operatorResolver = () -> 10L;

        Class<?> authorizerClass = Class.forName(
                "com.codecodify.crm.core.modules.receipt.payment.application.ReceiptAccessAuthorizer");
        Constructor<?> authorizerCtor = authorizerClass.getDeclaredConstructor(
                CurrentUserAccessor.class, UserApi.class, DeptApi.class,
                CustomerApi.class, OrderApi.class, DataPermissionApi.class);
        authorizerCtor.setAccessible(true);
        Object accessAuthorizer = authorizerCtor.newInstance(
                currentUserAccessor, userApi, deptApi, customerApi, orderApi, dataPermissionApi);

        Constructor<ReceiptApplicationService> serviceCtor =
                (Constructor<ReceiptApplicationService>) ReceiptApplicationService.class.getDeclaredConstructors()[0];
        serviceCtor.setAccessible(true);
        receiptService = serviceCtor.newInstance(
                planRepository, receiptRepository, receiptQueries, accessAuthorizer,
                customerApi, userApi, operatorResolver, writeTransactions, clock);

        when(currentUserAccessor.getCurrentUser()).thenReturn(Optional.of(
                new LoginUser(10L, 100L, Set.of("receipt:receipt:create", "receipt:receipt:approve"), Set.of("FINANCE"), false)));
        when(userApi.getUser(10L)).thenReturn(Optional.of(
                new UserDto(10L, "fin1", "陈财务", 100L, null, null, 0)));
        when(deptApi.getDept(100L)).thenReturn(Optional.of(
                new DeptDto(100L, 0L, "财务部", 10L, 0)));
    }

    @Test
    void createReceiptLocksCustomerOrderAndPlanEnforcesOverpaymentLimitAndCompletesPlanOnApprove() {
        CustomerDto customer = new CustomerDto(
                500L, "SunPower Benelux B.V.", "https://sunpower.nl", "sunpower.nl",
                "NL", "B", "DEAL", "EXHIBITION", "VIP", 10L, 100L,
                true, false, NOW, NOW, null, NOW);
        OrderDto approvedOrder = new OrderDto(
                9901L, "SO-NL-001", "荷兰 100 件光伏板合同", 500L, 9501L, 9801L, 600L,
                "USD", new BigDecimal("7.185000"), "CIF", "30% T/T, 70% before shipment",
                LocalDate.of(2026, 11, 29), LocalDate.of(2026, 12, 25),
                new BigDecimal("0.00"), new BigDecimal("300.0000"), new BigDecimal("50.0000"),
                new BigDecimal("6000.0000"), new BigDecimal("6350.0000"),
                2, 1, true, null, null, NOW, NOW, null,
                10L, 100L, 10L, 100L, null, List.of(), NOW);
        ReceiptPlan pendingPlan = ReceiptPlan.restore(
                8801L, 500L, 9901L, 1, ReceiptPaymentType.DEPOSIT, "USD",
                new BigDecimal("2000.0000"), LocalDate.of(2026, 12, 5), 3, null,
                ReceiptPlanStatus.PENDING, 10L, 100L, "第一期定金");

        when(customerApi.lockCustomer(500L)).thenReturn(Optional.of(customer));
        when(orderApi.lockOrder(9901L)).thenReturn(Optional.of(approvedOrder));
        when(planRepository.lockPlanById(8801L)).thenReturn(Optional.of(pendingPlan));
        when(receiptRepository.sumOccupiedReceiptAmountByOrderForUpdate(9901L, null))
                .thenReturn(new BigDecimal("0.0000"));
        when(receiptRepository.create(any(), eq(10L), eq(NOW))).thenReturn(7701L);

        // 1. 登记 2000 USD 定金回款：按“客户 → 订单 → 回款计划 → 防超收汇总 → 写回款单”顺序加锁
        long receiptId = receiptService.createReceipt(new ReceiptCreateCommand(
                "RC-NL-001", 500L, 9901L, 8801L, "DEPOSIT", "TT", "USD",
                new BigDecimal("7.210000"), new BigDecimal("2000.00"), new BigDecimal("25.00"),
                LocalDate.of(2026, 11, 29), "SWIFTTX001", null, null));

        assertThat(receiptId).isEqualTo(7701L);
        assertThat(pendingPlan.receiptId()).isEqualTo(7701L);
        InOrder lockOrder = inOrder(customerApi, orderApi, planRepository, receiptRepository);
        lockOrder.verify(customerApi).lockCustomer(500L);
        lockOrder.verify(orderApi).lockOrder(9901L);
        lockOrder.verify(planRepository).lockPlanById(8801L);
        lockOrder.verify(receiptRepository).sumOccupiedReceiptAmountByOrderForUpdate(9901L, null);
        lockOrder.verify(receiptRepository).create(any(), eq(10L), eq(NOW));

        // 2. 订单总额 6350，已占用 2000，剩余可收 4350；若再登记 4500 则触发防超收硬校验（1011001011）
        when(receiptRepository.sumOccupiedReceiptAmountByOrderForUpdate(9901L, null))
                .thenReturn(new BigDecimal("2000.0000"));
        assertThatThrownBy(() -> receiptService.createReceipt(new ReceiptCreateCommand(
                "RC-NL-002", 500L, 9901L, null, "BALANCE", "TT", "USD",
                new BigDecimal("7.220000"), new BigDecimal("4500.00"), new BigDecimal("30.00"),
                LocalDate.of(2026, 12, 10), "SWIFTTX002", null, null)))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(ReceiptErrorCodes.RECEIPT_AMOUNT_EXCEEDS_ORDER_REMAINING);

        // 3. 审批通过 7701L 时，同事务将关联回款计划 8801L 标记为已完成（COMPLETED）
        Receipt pendingReceipt = Receipt.restore(
                7701L, "RC-NL-001", 500L, 9901L, 8801L, ReceiptPaymentType.DEPOSIT, ReceiptPaymentMethod.TT,
                ReceiptAmounts.of("USD", new BigDecimal("7.210000"), new BigDecimal("2000.00"), new BigDecimal("25.00")),
                LocalDate.of(2026, 11, 29), "SWIFTTX001", ReceiptStatus.PENDING_APPROVAL,
                null, null, null, 10L, 100L, null);
        ReceiptView pendingView = new ReceiptView(
                7701L, "RC-NL-001", 500L, null, 9901L, 8801L, "DEPOSIT", "TT", "USD",
                new BigDecimal("7.210000"), new BigDecimal("2000.0000"), new BigDecimal("25.0000"),
                new BigDecimal("1975.0000"), LocalDate.of(2026, 11, 29), "SWIFTTX001",
                1, null, null, null, 10L, null, 100L, null, NOW);
        when(receiptQueries.getReceipt(7701L)).thenReturn(Optional.of(pendingView));
        when(receiptRepository.lockById(7701L)).thenReturn(Optional.of(pendingReceipt));
        when(receiptRepository.sumOccupiedReceiptAmountByOrderForUpdate(9901L, 7701L))
                .thenReturn(new BigDecimal("0.0000"));
        when(receiptRepository.update(any(), eq(10L), eq(NOW))).thenReturn(true);

        receiptService.approveReceipt(7701L);

        assertThat(pendingReceipt.status()).isEqualTo(ReceiptStatus.APPROVED);
        assertThat(pendingPlan.status()).isEqualTo(ReceiptPlanStatus.COMPLETED);
        verify(planRepository, org.mockito.Mockito.times(2)).updatePlan(eq(pendingPlan), eq(10L), eq(NOW));
    }
}

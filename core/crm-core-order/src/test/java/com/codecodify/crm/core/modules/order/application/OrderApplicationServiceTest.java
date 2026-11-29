package com.codecodify.crm.core.modules.order.application;

import com.codecodify.crm.core.modules.customer.api.ContactApi;
import com.codecodify.crm.core.modules.customer.api.CustomerApi;
import com.codecodify.crm.core.modules.customer.api.dto.CustomerDto;
import com.codecodify.crm.core.modules.opportunity.api.OpportunityApi;
import com.codecodify.crm.core.modules.order.contract.application.OrderApplicationService;
import com.codecodify.crm.core.modules.order.contract.application.dto.OrderCreateFromQuotationCommand;
import com.codecodify.crm.core.modules.order.contract.application.dto.OrderView;
import com.codecodify.crm.core.modules.order.contract.application.port.OrderQueryPort;
import com.codecodify.crm.core.modules.order.contract.domain.model.Order;
import com.codecodify.crm.core.modules.order.contract.domain.model.OrderApprovalStatus;
import com.codecodify.crm.core.modules.order.contract.domain.model.OrderFulfillmentStatus;
import com.codecodify.crm.core.modules.order.contract.domain.model.OrderIncoterm;
import com.codecodify.crm.core.modules.order.contract.domain.model.OrderOwnership;
import com.codecodify.crm.core.modules.order.contract.domain.model.OrderTermsAndPricing;
import com.codecodify.crm.core.modules.order.contract.domain.repository.OrderRepository;
import com.codecodify.crm.core.modules.order.support.audit.OrderAuditOperatorResolver;
import com.codecodify.crm.core.modules.order.support.transaction.OrderWriteTransactions;
import com.codecodify.crm.core.modules.product.api.ProductApi;
import com.codecodify.crm.core.modules.product.api.dto.ProductDto;
import com.codecodify.crm.core.modules.product.api.dto.QuotePriceEvaluationDto;
import com.codecodify.crm.core.modules.quotation.api.PricingCalculator;
import com.codecodify.crm.core.modules.quotation.api.QuotationApi;
import com.codecodify.crm.core.modules.quotation.api.dto.PricingCalculationResult;
import com.codecodify.crm.core.modules.quotation.api.dto.QuotationDto;
import com.codecodify.crm.core.modules.quotation.api.dto.QuotationItemDto;
import com.codecodify.crm.core.modules.system.api.auth.CurrentUserAccessor;
import com.codecodify.crm.core.modules.system.api.auth.LoginUser;
import com.codecodify.crm.core.modules.system.api.datapermission.DataPermissionApi;
import com.codecodify.crm.core.modules.system.api.dept.DeptApi;
import com.codecodify.crm.core.modules.system.api.dept.DeptDto;
import com.codecodify.crm.core.modules.system.api.user.UserApi;
import com.codecodify.crm.core.modules.system.api.user.UserDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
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
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link OrderApplicationService} 报价单转订单加锁顺序及订单审批联动客户成交与商机赢单单元测试。
 */
class OrderApplicationServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-29T12:00:00Z");

    private final OrderRepository orderRepository = mock(OrderRepository.class);
    private final OrderQueryPort orderQueries = mock(OrderQueryPort.class);
    private final PricingCalculator pricingCalculator = mock(PricingCalculator.class);
    private final CustomerApi customerApi = mock(CustomerApi.class);
    private final ContactApi contactApi = mock(ContactApi.class);
    private final OpportunityApi opportunityApi = mock(OpportunityApi.class);
    private final QuotationApi quotationApi = mock(QuotationApi.class);
    private final ProductApi productApi = mock(ProductApi.class);
    private final UserApi userApi = mock(UserApi.class);
    private final DeptApi deptApi = mock(DeptApi.class);
    private final CurrentUserAccessor currentUserAccessor = mock(CurrentUserAccessor.class);
    private final DataPermissionApi dataPermissionApi = mock(DataPermissionApi.class);
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    private OrderApplicationService orderService;

    @BeforeEach
    void setUp() throws Exception {
        PlatformTransactionManager tm = mock(PlatformTransactionManager.class);
        when(tm.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        var writeTransactions = new OrderWriteTransactions(tm);
        OrderAuditOperatorResolver operatorResolver = () -> 10L;

        Class<?> authorizerClass = Class.forName(
                "com.codecodify.crm.core.modules.order.contract.application.OrderAccessAuthorizer");
        Constructor<?> authorizerCtor = authorizerClass.getDeclaredConstructor(
                CurrentUserAccessor.class, UserApi.class, DeptApi.class,
                CustomerApi.class, ContactApi.class, OpportunityApi.class, QuotationApi.class,
                DataPermissionApi.class);
        authorizerCtor.setAccessible(true);
        Object accessAuthorizer = authorizerCtor.newInstance(
                currentUserAccessor, userApi, deptApi, customerApi, contactApi,
                opportunityApi, quotationApi, dataPermissionApi);

        Constructor<OrderApplicationService> serviceCtor =
                (Constructor<OrderApplicationService>) OrderApplicationService.class.getDeclaredConstructors()[0];
        serviceCtor.setAccessible(true);
        orderService = serviceCtor.newInstance(
                orderRepository, orderQueries, List.of(), pricingCalculator, accessAuthorizer,
                customerApi, opportunityApi, quotationApi, productApi, userApi,
                operatorResolver, writeTransactions, clock);

        when(currentUserAccessor.getCurrentUser()).thenReturn(Optional.of(
                new LoginUser(10L, 100L, Set.of("order:order:create", "order:order:approve"), Set.of("SALES_MANAGER"), false)));
        when(userApi.getUser(10L)).thenReturn(Optional.of(
                new UserDto(10L, "sales1", "张业务", 100L, null, null, 0)));
        when(deptApi.getDept(100L)).thenReturn(Optional.of(
                new DeptDto(100L, 0L, "欧洲销售部", 10L, 0)));
    }

    @Test
    void createOrderFromQuotationLocksParentsInOrderAndApproveMarksCustomerDealtAndOpportunityWon() {
        CustomerDto customer = new CustomerDto(
                500L, "SunPower Benelux B.V.", "https://sunpower.nl", "sunpower.nl",
                "NL", "C", "INQUIRY", "EXHIBITION", "VIP", 10L, 100L,
                false, false, NOW, NOW, null, NOW);
        QuotationDto piQuotation = new QuotationDto(
                9801L, "QT-NL-001", 500L, 9501L, 600L, "USD", new BigDecimal("7.185000"),
                "CIF", LocalDate.of(2026, 12, 29), new BigDecimal("0.00"),
                new BigDecimal("300.0000"), new BigDecimal("50.0000"),
                new BigDecimal("6000.0000"), new BigDecimal("6350.0000"),
                false, 6, null, "PI-NL-001", NOW, 10L, 100L, "CIF Rotterdam",
                List.of(new QuotationItemDto(1L, 9801L, 8001L, "CS-600W", "600W 光伏板", "PCS",
                        100, new BigDecimal("66.0000"), new BigDecimal("60.0000"),
                        new BigDecimal("6000.0000"), false, false, null)),
                NOW);
        ProductDto product = new ProductDto(
                8001L, "CS-600W", "600W 光伏板", "600W Solar Panel",
                100L, "PCS", 50, null, null, "USD",
                new BigDecimal("70.0000"), new BigDecimal("60.0000"), new BigDecimal("50.0000"),
                0, null, List.of(), NOW);

        when(quotationApi.getQuotation(9801L)).thenReturn(Optional.of(piQuotation));
        when(customerApi.lockCustomer(500L)).thenReturn(Optional.of(customer));
        when(quotationApi.lockQuotation(9801L)).thenReturn(Optional.of(piQuotation));
        when(productApi.lockProducts(List.of(8001L))).thenReturn(Map.of(8001L, product));
        when(productApi.evaluateQuotePrice(eq(8001L), eq(100), eq(new BigDecimal("60.0000"))))
                .thenReturn(new QuotePriceEvaluationDto(8001L, "CS-600W", "USD", 100, 50, false,
                        new BigDecimal("66.0000"), new BigDecimal("60.0000"), false));
        when(pricingCalculator.calculate(any())).thenReturn(new PricingCalculationResult(
                new BigDecimal("6000.0000"), new BigDecimal("6000.0000"), new BigDecimal("6350.0000"), false));
        when(orderRepository.create(any(), eq(10L), eq(NOW))).thenReturn(9901L);

        long orderId = orderService.createOrderFromQuotation(new OrderCreateFromQuotationCommand(
                9801L, "SO-NL-001", null, "30% T/T, 70% before shipment",
                LocalDate.of(2026, 11, 29), LocalDate.of(2026, 12, 25), null, null));

        assertThat(orderId).isEqualTo(9901L);
        // 严格按“客户 → 商机 → 报价单 → 产品（ID 升序）→ 写订单”的顺序加锁
        InOrder lockOrder = inOrder(customerApi, opportunityApi, quotationApi, productApi, orderRepository);
        lockOrder.verify(customerApi).lockCustomer(500L);
        lockOrder.verify(opportunityApi).validateOpportunityBelongsToCustomer(9501L, 500L);
        lockOrder.verify(quotationApi).lockQuotation(9801L);
        lockOrder.verify(productApi).lockProducts(List.of(8001L));
        lockOrder.verify(orderRepository).create(any(), eq(10L), eq(NOW));

        // 审批通过时：按“客户 → 商机 → 订单”顺序加锁，并同事务标记客户已成交、推进关联商机赢单
        ArgumentCaptor<Order> orderCaptor = ArgumentCaptor.forClass(Order.class);
        verify(orderRepository).create(orderCaptor.capture(), eq(10L), eq(NOW));
        Order created = orderCaptor.getValue();
        Order pendingOrder = Order.restore(
                9901L, created.orderNo(), created.title(), created.customerId(), created.opportunityId(),
                created.quotationId(), created.contactId(), created.termsAndPricing(),
                OrderApprovalStatus.PENDING_APPROVAL, OrderFulfillmentStatus.PENDING_CONFIRM, false,
                null, null, null, null, null, null, null,
                OrderOwnership.of(10L, 100L, 10L, 100L), created.remark());
        OrderView pendingView = new OrderView(
                9901L, created.orderNo(), created.title(), 500L, null, 9501L, 9801L, 600L,
                "USD", new BigDecimal("7.185000"), "CIF", "30% T/T",
                LocalDate.of(2026, 11, 29), LocalDate.of(2026, 12, 25),
                new BigDecimal("0.00"), new BigDecimal("300.0000"), new BigDecimal("50.0000"),
                new BigDecimal("6000.0000"), new BigDecimal("6350.0000"),
                1, 0, false, null, null, null, null, null, null, null,
                10L, null, 100L, 10L, null, 100L, null, List.of(), NOW);
        when(orderQueries.getOrder(9901L)).thenReturn(Optional.of(pendingView));
        when(orderRepository.lockById(9901L)).thenReturn(Optional.of(pendingOrder));
        when(orderRepository.update(any(), eq(10L), eq(NOW))).thenReturn(true);

        orderService.approveOrder(9901L);

        verify(customerApi).markCustomerDealt(500L);
        verify(opportunityApi).markOpportunityWonIfOpen(9501L);
    }
}

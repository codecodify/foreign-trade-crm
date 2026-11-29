package com.codecodify.crm.core.modules.quotation.application;

import com.codecodify.crm.core.modules.customer.api.ContactApi;
import com.codecodify.crm.core.modules.customer.api.CustomerApi;
import com.codecodify.crm.core.modules.customer.api.dto.CustomerDto;
import com.codecodify.crm.core.modules.opportunity.api.OpportunityApi;
import com.codecodify.crm.core.modules.product.api.ProductApi;
import com.codecodify.crm.core.modules.product.api.dto.ProductDto;
import com.codecodify.crm.core.modules.product.api.dto.QuotePriceEvaluationDto;
import com.codecodify.crm.core.modules.quotation.api.PricingCalculator;
import com.codecodify.crm.core.modules.quotation.quote.application.QuotationApplicationService;
import com.codecodify.crm.core.modules.quotation.quote.application.dto.QuotationCreateCommand;
import com.codecodify.crm.core.modules.quotation.quote.application.dto.QuotationItemCommand;
import com.codecodify.crm.core.modules.quotation.quote.application.port.QuotationQueryPort;
import com.codecodify.crm.core.modules.quotation.quote.domain.model.Quotation;
import com.codecodify.crm.core.modules.quotation.quote.domain.repository.QuotationRepository;
import com.codecodify.crm.core.modules.quotation.support.audit.QuotationAuditOperatorResolver;
import com.codecodify.crm.core.modules.quotation.support.transaction.QuotationWriteTransactions;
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
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link QuotationApplicationService} 阶梯计价、底价审批触发与建单时汇率单元测试。
 */
class QuotationApplicationServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-29T12:00:00Z");

    private final QuotationRepository quotationRepository = mock(QuotationRepository.class);
    private final QuotationQueryPort quotationQueries = mock(QuotationQueryPort.class);
    private final CustomerApi customerApi = mock(CustomerApi.class);
    private final ContactApi contactApi = mock(ContactApi.class);
    private final OpportunityApi opportunityApi = mock(OpportunityApi.class);
    private final ProductApi productApi = mock(ProductApi.class);
    private final UserApi userApi = mock(UserApi.class);
    private final DeptApi deptApi = mock(DeptApi.class);
    private final CurrentUserAccessor currentUserAccessor = mock(CurrentUserAccessor.class);
    private final DataPermissionApi dataPermissionApi = mock(DataPermissionApi.class);
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    private QuotationApplicationService quotationService;

    @BeforeEach
    void setUp() throws Exception {
        PlatformTransactionManager tm = mock(PlatformTransactionManager.class);
        when(tm.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        var writeTransactions = new QuotationWriteTransactions(tm);
        QuotationAuditOperatorResolver operatorResolver = () -> 10L;

        Class<?> calcClass = Class.forName(
                "com.codecodify.crm.core.modules.quotation.quote.application.DefaultStandardPricingCalculator");
        Constructor<?> calcCtor = calcClass.getDeclaredConstructor();
        calcCtor.setAccessible(true);
        PricingCalculator calculator = (PricingCalculator) calcCtor.newInstance();

        Class<?> authorizerClass = Class.forName(
                "com.codecodify.crm.core.modules.quotation.quote.application.QuotationAccessAuthorizer");
        Constructor<?> authorizerCtor = authorizerClass.getDeclaredConstructor(
                CurrentUserAccessor.class, UserApi.class, DeptApi.class,
                CustomerApi.class, ContactApi.class, OpportunityApi.class, DataPermissionApi.class);
        authorizerCtor.setAccessible(true);
        Object accessAuthorizer = authorizerCtor.newInstance(
                currentUserAccessor, userApi, deptApi, customerApi, contactApi, opportunityApi, dataPermissionApi);

        Constructor<QuotationApplicationService> serviceCtor =
                (Constructor<QuotationApplicationService>) QuotationApplicationService.class.getDeclaredConstructors()[0];
        serviceCtor.setAccessible(true);
        quotationService = serviceCtor.newInstance(
                quotationRepository, quotationQueries, List.of(), calculator, accessAuthorizer,
                customerApi, productApi, userApi, operatorResolver, writeTransactions, clock);

        when(currentUserAccessor.getCurrentUser()).thenReturn(Optional.of(
                new LoginUser(10L, 100L, Set.of("quotation:quotation:create"), Set.of("SALES"), false)));
        when(userApi.getUser(10L)).thenReturn(Optional.of(
                new UserDto(10L, "sales1", "张业务", 100L, null, null, 0)));
        when(deptApi.getDept(100L)).thenReturn(Optional.of(
                new DeptDto(100L, 0L, "欧洲销售部", 10L, 0)));
        ProductDto product = new ProductDto(
                8001L, "CS-600W", "600W 光伏板", "600W Solar Panel",
                100L, "PCS", 50, null, null, "USD",
                new BigDecimal("70.0000"), new BigDecimal("60.0000"), new BigDecimal("50.0000"),
                0, null, List.of(), NOW);
        CustomerDto customer = new CustomerDto(
                500L, "SunPower Benelux B.V.", "https://sunpower.nl", "sunpower.nl",
                "NL", "B", "INQUIRY", "EXHIBITION", "VIP", 10L, 100L,
                false, false, NOW, NOW, null, NOW);
        when(customerApi.lockCustomer(500L)).thenReturn(Optional.of(customer));
        when(productApi.lockProducts(List.of(8001L))).thenReturn(Map.of(8001L, product));
    }

    @Test
    void createQuotationFlagsApprovalRequiredWhenUnitPriceIsBelowFloorPrice() {
        // 业务员给 100 件报出 58.00 单价（低于底价 60.00 -> belowFloorPrice = true）
        when(productApi.evaluateQuotePrice(eq(8001L), eq(100), eq(new BigDecimal("58.00"))))
                .thenReturn(new QuotePriceEvaluationDto(
                        8001L, "CS-600W", "USD", 100, 50, false,
                        new BigDecimal("66.0000"), new BigDecimal("58.0000"), true));
        when(quotationRepository.create(any(), eq(10L), eq(NOW))).thenReturn(9801L);

        long quoteId = quotationService.createQuotation(new QuotationCreateCommand(
                "QT-NL-001", 500L, 9501L, 600L, "USD", new BigDecimal("7.185000"),
                "CIF", null, new BigDecimal("0.00"), new BigDecimal("300.00"), new BigDecimal("50.00"),
                null, "CIF Rotterdam",
                List.of(new QuotationItemCommand(8001L, 100, new BigDecimal("58.00"), null))));

        assertThat(quoteId).isEqualTo(9801L);
        // 先锁客户行、再锁商机行、最后锁产品行，然后才写报价单；新建路径不走不带锁的客户查询
        InOrder lockOrder = inOrder(customerApi, opportunityApi, productApi, quotationRepository);
        lockOrder.verify(customerApi).lockCustomer(500L);
        lockOrder.verify(opportunityApi).validateOpportunityBelongsToCustomer(9501L, 500L);
        lockOrder.verify(productApi).lockProducts(List.of(8001L));
        lockOrder.verify(quotationRepository).create(any(), eq(10L), eq(NOW));
        verify(contactApi).validateContactBelongsToCustomer(600L, 500L);
        verify(customerApi, never()).getCustomer(anyLong());

        ArgumentCaptor<Quotation> captor = ArgumentCaptor.forClass(Quotation.class);
        verify(quotationRepository).create(captor.capture(), eq(10L), eq(NOW));
        Quotation created = captor.getValue();
        // 货值 100 * 58 = 5800.0000，加运费 300 + 保费 50 = 6150.0000；因低于底价，approvalRequired = true
        assertThat(created.itemsTotalAmount()).isEqualByComparingTo("5800.0000");
        assertThat(created.totalAmount()).isEqualByComparingTo("6150.0000");
        assertThat(created.exchangeRate()).isEqualByComparingTo("7.185000");
        assertThat(created.approvalRequired()).isTrue();
    }
}

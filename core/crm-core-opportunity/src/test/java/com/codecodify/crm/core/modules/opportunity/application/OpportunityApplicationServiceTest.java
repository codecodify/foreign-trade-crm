package com.codecodify.crm.core.modules.opportunity.application;

import com.codecodify.crm.core.modules.activity.api.ActivityApi;
import com.codecodify.crm.core.modules.customer.api.ContactApi;
import com.codecodify.crm.core.modules.customer.api.CustomerApi;
import com.codecodify.crm.core.modules.customer.api.dto.CustomerDto;
import com.codecodify.crm.core.modules.opportunity.pipeline.application.OpportunityApplicationService;
import com.codecodify.crm.core.modules.opportunity.pipeline.application.dto.OpportunityCreateCommand;
import com.codecodify.crm.core.modules.opportunity.pipeline.application.dto.OpportunityItemCommand;
import com.codecodify.crm.core.modules.opportunity.pipeline.application.port.OpportunityQueryPort;
import com.codecodify.crm.core.modules.opportunity.pipeline.domain.model.Opportunity;
import com.codecodify.crm.core.modules.opportunity.pipeline.domain.repository.OpportunityRepository;
import com.codecodify.crm.core.modules.opportunity.support.audit.OpportunityAuditOperatorResolver;
import com.codecodify.crm.core.modules.opportunity.support.transaction.OpportunityWriteTransactions;
import com.codecodify.crm.core.modules.product.api.ProductApi;
import com.codecodify.crm.core.modules.product.api.dto.ProductDto;
import com.codecodify.crm.core.modules.product.api.dto.QuotePriceEvaluationDto;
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
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link OpportunityApplicationService} 商机创建与阶梯建议单价汇总单元测试。
 */
class OpportunityApplicationServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-29T12:00:00Z");

    private final OpportunityRepository opportunityRepository = mock(OpportunityRepository.class);
    private final OpportunityQueryPort opportunityQueries = mock(OpportunityQueryPort.class);
    private final CustomerApi customerApi = mock(CustomerApi.class);
    private final ContactApi contactApi = mock(ContactApi.class);
    private final ProductApi productApi = mock(ProductApi.class);
    private final ActivityApi activityApi = mock(ActivityApi.class);
    private final UserApi userApi = mock(UserApi.class);
    private final DeptApi deptApi = mock(DeptApi.class);
    private final CurrentUserAccessor currentUserAccessor = mock(CurrentUserAccessor.class);
    private final DataPermissionApi dataPermissionApi = mock(DataPermissionApi.class);
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    private OpportunityApplicationService opportunityService;

    @BeforeEach
    void setUp() throws Exception {
        PlatformTransactionManager tm = mock(PlatformTransactionManager.class);
        when(tm.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        var writeTransactions = new OpportunityWriteTransactions(tm);
        OpportunityAuditOperatorResolver operatorResolver = () -> 10L;

        Class<?> authorizerClass = Class.forName(
                "com.codecodify.crm.core.modules.opportunity.pipeline.application.OpportunityAccessAuthorizer");
        Constructor<?> authorizerCtor = authorizerClass.getDeclaredConstructor(
                CurrentUserAccessor.class, UserApi.class, DeptApi.class,
                CustomerApi.class, ContactApi.class, DataPermissionApi.class);
        authorizerCtor.setAccessible(true);
        Object accessAuthorizer = authorizerCtor.newInstance(
                currentUserAccessor, userApi, deptApi, customerApi, contactApi, dataPermissionApi);

        Constructor<OpportunityApplicationService> serviceCtor =
                (Constructor<OpportunityApplicationService>) OpportunityApplicationService.class.getDeclaredConstructors()[0];
        serviceCtor.setAccessible(true);
        opportunityService = serviceCtor.newInstance(
                opportunityRepository, opportunityQueries, List.of(), accessAuthorizer,
                customerApi, contactApi, productApi, activityApi, userApi,
                operatorResolver, writeTransactions, clock);

        when(currentUserAccessor.getCurrentUser()).thenReturn(Optional.of(
                new LoginUser(10L, 100L, Set.of("opportunity:opportunity:create"), Set.of("SALES"), false)));
        when(userApi.getUser(10L)).thenReturn(Optional.of(
                new UserDto(10L, "sales1", "张业务", 100L, null, null, 0)));
        when(deptApi.getDept(100L)).thenReturn(Optional.of(
                new DeptDto(100L, 0L, "欧洲销售部", 10L, 0)));
    }

    @Test
    void createOpportunityResolvesTierRecommendedPriceAndCalculatesExpectedAmountFromItems() {
        when(customerApi.lockCustomer(500L)).thenReturn(Optional.of(new CustomerDto(
                500L, "Nordic Solar ApS", "https://nordicsolar.dk", "nordicsolar.dk",
                "DK", "B", "INQUIRY", "EXHIBITION", "VIP", 10L, 100L,
                false, false, NOW, NOW, null, NOW)));
        when(productApi.lockProducts(List.of(8001L))).thenReturn(Map.of(8001L, new ProductDto(
                8001L, "SP-550W", "550W 单晶光伏组件", "550W Mono Solar Panel",
                100L, "PCS", 50, null, null, "USD",
                new BigDecimal("70.0000"), new BigDecimal("60.0000"), new BigDecimal("52.0000"),
                0, null, List.of(), NOW)));
        // 采购 200 件命中阶梯建议单价 62.0000
        when(productApi.evaluateQuotePrice(eq(8001L), eq(200), any())).thenReturn(
                new QuotePriceEvaluationDto(8001L, "SP-550W", "USD", 200, 50, false,
                        new BigDecimal("62.0000"), new BigDecimal("70.0000"), false));
        when(opportunityRepository.create(any(), eq(10L), eq(NOW))).thenReturn(9501L);

        long oppId = opportunityService.createOpportunity(new OpportunityCreateCommand(
                "丹麦哥本哈根 200 件光伏板首单商机",
                500L,
                600L,
                "SAMPLING",
                null,
                "USD",
                null,
                LocalDate.of(2026, 12, 20),
                null,
                "样品测试通过即签 PI",
                List.of(new OpportunityItemCommand(8001L, 200, null, "按 200 件阶梯价"))));

        assertThat(oppId).isEqualTo(9501L);
        // 先锁客户行、再按 ID 升序锁产品行，然后才写商机；新建路径不走不带锁的客户查询
        InOrder lockOrder = inOrder(customerApi, productApi, opportunityRepository);
        lockOrder.verify(customerApi).lockCustomer(500L);
        lockOrder.verify(productApi).lockProducts(List.of(8001L));
        lockOrder.verify(opportunityRepository).create(any(), eq(10L), eq(NOW));
        verify(contactApi).validateContactBelongsToCustomer(600L, 500L);
        verify(customerApi, never()).getCustomer(anyLong());

        ArgumentCaptor<Opportunity> oppCaptor = ArgumentCaptor.forClass(Opportunity.class);
        verify(opportunityRepository).create(oppCaptor.capture(), eq(10L), eq(NOW));
        Opportunity created = oppCaptor.getValue();
        // 200 * 62.00 = 12400.0000；样品中阶段默认赢率 50%，加权预测金额 6200.0000
        assertThat(created.expectedAmount()).isEqualByComparingTo("12400.0000");
        assertThat(created.winRate()).isEqualTo(50);
        assertThat(created.weightedAmount()).isEqualByComparingTo("6200.0000");
    }
}

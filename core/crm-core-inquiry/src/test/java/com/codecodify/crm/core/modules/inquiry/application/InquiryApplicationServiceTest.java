package com.codecodify.crm.core.modules.inquiry.application;

import com.codecodify.crm.core.modules.customer.api.CustomerApi;
import com.codecodify.crm.core.modules.customer.api.dto.CustomerDupMatchDto;
import com.codecodify.crm.core.modules.inquiry.api.InquiryClassifier;
import com.codecodify.crm.core.modules.inquiry.inbox.application.InquiryApplicationService;
import com.codecodify.crm.core.modules.inquiry.inbox.application.dto.InquiryCreateCommand;
import com.codecodify.crm.core.modules.inquiry.inbox.application.dto.InquiryFirstReplyView;
import com.codecodify.crm.core.modules.inquiry.inbox.application.dto.InquiryStatisticsView;
import com.codecodify.crm.core.modules.inquiry.inbox.application.port.InquiryQueryPort;
import com.codecodify.crm.core.modules.inquiry.inbox.domain.model.Inquiry;
import com.codecodify.crm.core.modules.inquiry.inbox.domain.model.InquiryStatus;
import com.codecodify.crm.core.modules.inquiry.inbox.domain.repository.InquiryRepository;
import com.codecodify.crm.core.modules.inquiry.support.audit.InquiryAuditOperatorResolver;
import com.codecodify.crm.core.modules.inquiry.support.transaction.InquiryWriteTransactions;
import com.codecodify.crm.core.modules.lead.api.LeadApi;
import com.codecodify.crm.core.modules.product.api.ProductApi;
import com.codecodify.crm.core.modules.system.api.auth.CurrentUserAccessor;
import com.codecodify.crm.core.modules.system.api.datapermission.DataPermissionApi;
import com.codecodify.crm.core.modules.system.api.dept.DeptApi;
import com.codecodify.crm.core.modules.system.api.dept.DeptDto;
import com.codecodify.crm.core.modules.system.api.role.PermissionChecker;
import com.codecodify.crm.core.modules.system.api.user.UserApi;
import com.codecodify.crm.core.modules.system.api.user.UserDto;
import com.codecodify.crm.core.modules.system.api.user.OnlineStatusApi;
import com.codecodify.crm.core.modules.system.api.user.WorkSchedule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.lang.reflect.Constructor;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link InquiryApplicationService} 老客优先与产品线自动分配规则链单元测试。
 */
class InquiryApplicationServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-29T10:00:00Z");

    private final InquiryRepository inquiryRepository = mock(InquiryRepository.class);
    private final InquiryQueryPort inquiryQueries = mock(InquiryQueryPort.class);
    private final LeadApi leadApi = mock(LeadApi.class);
    private final CustomerApi customerApi = mock(CustomerApi.class);
    private final ProductApi productApi = mock(ProductApi.class);
    private final UserApi userApi = mock(UserApi.class);
    private final DeptApi deptApi = mock(DeptApi.class);
    private final CurrentUserAccessor currentUserAccessor = mock(CurrentUserAccessor.class);
    private final DataPermissionApi dataPermissionApi = mock(DataPermissionApi.class);
    private final PermissionChecker permissionChecker = mock(PermissionChecker.class);
    private final OnlineStatusApi onlineStatusApi = mock(OnlineStatusApi.class);
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    private InquiryApplicationService inquiryService;

    @BeforeEach
    void setUp() throws Exception {
        PlatformTransactionManager tm = mock(PlatformTransactionManager.class);
        when(tm.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        var writeTransactions = new InquiryWriteTransactions(tm);
        InquiryAuditOperatorResolver operatorResolver = () -> 10L;

        Class<?> classifierClass = Class.forName(
                "com.codecodify.crm.core.modules.inquiry.inbox.application.DefaultRuleInquiryClassifier");
        Constructor<?> classifierCtor = classifierClass.getDeclaredConstructor();
        classifierCtor.setAccessible(true);
        InquiryClassifier classifier = (InquiryClassifier) classifierCtor.newInstance();

        Class<?> authorizerClass = Class.forName(
                "com.codecodify.crm.core.modules.inquiry.inbox.application.InquiryAccessAuthorizer");
        Constructor<?> authorizerCtor = authorizerClass.getDeclaredConstructor(
                CurrentUserAccessor.class, UserApi.class, DeptApi.class,
                DataPermissionApi.class, PermissionChecker.class);
        authorizerCtor.setAccessible(true);
        Object authorizer = authorizerCtor.newInstance(
                currentUserAccessor, userApi, deptApi, dataPermissionApi, permissionChecker);

        Class<?> resolverClass = Class.forName(
                "com.codecodify.crm.core.modules.inquiry.inbox.application.InquiryAssignmentResolver");
        Constructor<?> resolverCtor = resolverClass.getDeclaredConstructor(
                CustomerApi.class, ProductApi.class, authorizerClass);
        resolverCtor.setAccessible(true);
        Object assignmentResolver = resolverCtor.newInstance(customerApi, productApi, authorizer);

        Constructor<InquiryApplicationService> serviceCtor =
                (Constructor<InquiryApplicationService>) InquiryApplicationService.class.getDeclaredConstructors()[0];
        serviceCtor.setAccessible(true);
        inquiryService = serviceCtor.newInstance(
                inquiryRepository, inquiryQueries, classifier, assignmentResolver, authorizer,
                leadApi, customerApi, productApi, userApi, onlineStatusApi,
                operatorResolver, writeTransactions, clock);

        when(userApi.getUser(20L)).thenReturn(Optional.of(
                new UserDto(20L, "old_owner", "老客业务员", 200L, null, null, 0)));
        when(deptApi.getDept(200L)).thenReturn(Optional.of(
                new DeptDto(200L, 0L, "外贸一部", 20L, 0)));
        when(userApi.getUser(30L)).thenReturn(Optional.of(
                new UserDto(30L, "prod_owner", "光伏产品线负责人", 300L, null, null, 0)));
        when(deptApi.getDept(300L)).thenReturn(Optional.of(
                new DeptDto(300L, 0L, "光伏事业部", 30L, 0)));
    }

    @Test
    void autoAssignPrioritizesOldCustomerOwnerOverProductLineOwnerAndFallsBackToPendingPool() {
        when(inquiryRepository.create(any(), eq(10L), eq(NOW))).thenReturn(7001L, 7002L, 7003L);

        // 1. 既命中老客户（负责人 20L），又带了产品分类 500L（产品线负责人 30L） -> 老客优先分给 20L（OLD_CUSTOMER）
        when(customerApi.checkDuplicates(any())).thenReturn(List.of(
                new CustomerDupMatchDto(800L, "SolarTech Iberia", "PRIVATE", 20L,
                        "老客业务员", "外贸一部", "EMAIL", "c***@solartech.es", true)));
        when(productApi.resolveCategoryOwnerUserId(500L)).thenReturn(Optional.of(30L));

        inquiryService.createInquiry(new InquiryCreateCommand(
                "WEBSITE_FORM", "Repeat order for 550W panels", "Need 1000 pcs",
                "SolarTech Iberia", "Carlos", "carlos@solartech.es", null, null,
                "https://solartech.es", "ES", null, 500L, 1000, null));

        ArgumentCaptor<Inquiry> captor = ArgumentCaptor.forClass(Inquiry.class);
        verify(inquiryRepository).create(captor.capture(), eq(10L), eq(NOW));
        Inquiry first = captor.getValue();
        assertThat(first.grade().name()).isEqualTo("A");
        assertThat(first.status()).isEqualTo(InquiryStatus.ASSIGNED);
        assertThat(first.ownerUserId()).isEqualTo(20L);
        assertThat(first.assignRule()).isEqualTo("OLD_CUSTOMER");

        // 2. 新客户未命中老客查重，但携带了产品分类 500L -> 按产品线分给 30L（PRODUCT_LINE）
        when(customerApi.checkDuplicates(any())).thenReturn(List.of());
        inquiryService.createInquiry(new InquiryCreateCommand(
                "EMAIL", "New inquiry for solar panels", "Please send price list",
                "Baltic Energy", "Janis", "janis@balticenergy.lv", null, null,
                null, "LV", null, 500L, 500, null));

        ArgumentCaptor<Inquiry> captor2 = ArgumentCaptor.forClass(Inquiry.class);
        verify(inquiryRepository, org.mockito.Mockito.times(2)).create(captor2.capture(), eq(10L), eq(NOW));
        Inquiry second = captor2.getAllValues().get(1);
        assertThat(second.status()).isEqualTo(InquiryStatus.ASSIGNED);
        assertThat(second.ownerUserId()).isEqualTo(30L);
        assertThat(second.assignRule()).isEqualTo("PRODUCT_LINE");

        // 3. 新客户且未指定产品线 -> 进入待领抢单池（PENDING_ASSIGN = 2，ownerUserId = null）
        inquiryService.createInquiry(new InquiryCreateCommand(
                "PLATFORM", "General partnership inquiry", "Looking for supplier",
                null, "Alex", "alex@buyer.com", null, null,
                null, "US", null, null, null, null));

        ArgumentCaptor<Inquiry> captor3 = ArgumentCaptor.forClass(Inquiry.class);
        verify(inquiryRepository, org.mockito.Mockito.times(3)).create(captor3.capture(), eq(10L), eq(NOW));
        Inquiry third = captor3.getAllValues().get(2);
        assertThat(third.status()).isEqualTo(InquiryStatus.PENDING_ASSIGN);
        assertThat(third.ownerUserId()).isNull();

        // 4. 新建询盘携带 productId 且未显式指定分类时：在写事务内先经 lockProducts 锁产品行并解析其所属分类
        var lockedProduct = new com.codecodify.crm.core.modules.product.api.dto.ProductDto(
                8001L, "SP-550W", "550W 组件", "550W Solar Panel",
                500L, "PCS", 50, null, null, "USD",
                new java.math.BigDecimal("70.0000"), new java.math.BigDecimal("60.0000"),
                new java.math.BigDecimal("50.0000"), 0, null, List.of(), NOW);
        when(productApi.lockProducts(List.of(8001L))).thenReturn(java.util.Map.of(8001L, lockedProduct));
        when(inquiryRepository.create(any(), eq(10L), eq(NOW))).thenReturn(7004L);

        inquiryService.createInquiry(new InquiryCreateCommand(
                "EMAIL", "Inquiry for 550W panel", "Please quote 300 pcs",
                "Nordic Buyer", "Erik", "erik@nordicbuyer.se", null, null,
                null, "SE", 8001L, null, 300, null));

        org.mockito.InOrder lockOrder = org.mockito.Mockito.inOrder(productApi, inquiryRepository);
        lockOrder.verify(productApi).lockProducts(List.of(8001L));
        lockOrder.verify(inquiryRepository).create(any(), eq(10L), eq(NOW));
        org.mockito.Mockito.verify(productApi, org.mockito.Mockito.never()).getProduct(org.mockito.ArgumentMatchers.anyLong());
    }

    @Test
    void statisticsAverageFirstReplyByEachOwnersWorkingSchedule() {
        Instant start = Instant.parse("2026-11-01T00:00:00Z");
        Instant end = Instant.parse("2026-12-01T00:00:00Z");
        java.time.ZoneId shanghai = java.time.ZoneId.of("Asia/Shanghai");
        java.util.Set<java.time.DayOfWeek> weekdays =
                java.util.EnumSet.range(java.time.DayOfWeek.MONDAY, java.time.DayOfWeek.FRIDAY);
        when(inquiryQueries.getStatistics(start, end)).thenReturn(new InquiryStatisticsView(
                2L, 0L, 2L, 0L, 2L, new java.math.BigDecimal("90000.000"), null, 0L));
        // 两条询盘都是周五 20:00（上海时间）收到、下周一 10:00 回复
        Instant created = Instant.parse("2026-11-27T12:00:00Z");
        Instant replied = Instant.parse("2026-11-30T02:00:00Z");
        when(inquiryQueries.listFirstReplies(start, end)).thenReturn(java.util.List.of(
                new InquiryFirstReplyView(20L, created, replied),
                new InquiryFirstReplyView(null, created, replied)));
        when(onlineStatusApi.getGlobalWorkSchedule()).thenReturn(
                new WorkSchedule(weekdays, shanghai, java.time.LocalTime.of(9, 0), java.time.LocalTime.of(18, 0)));
        // 负责人 20 是晚班 14:00–22:00：周五 20:00–22:00 算 2 小时，周一 10:00 尚未上班
        when(onlineStatusApi.getWorkSchedules(java.util.Set.of(20L))).thenReturn(java.util.Map.of(20L,
                new WorkSchedule(weekdays, shanghai, java.time.LocalTime.of(14, 0), java.time.LocalTime.of(22, 0))));

        InquiryStatisticsView view = inquiryService.getStatisticsRaw(start, end);

        // 全局作息（无负责人的一条）：周一 9:00–10:00 算 1 小时；(7200 + 3600) / 2 = 5400 秒
        assertThat(view.avgFirstReplyWorkingSeconds()).isEqualByComparingTo("5400.000");
        assertThat(view.workingTimeSampleCount()).isEqualTo(2L);
        // 自然时间均值原样保留
        assertThat(view.avgFirstReplySeconds()).isEqualByComparingTo("90000.000");
    }
}

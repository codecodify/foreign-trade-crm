package com.codecodify.crm.core.modules.statistics.dashboard.application;

import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.customer.api.CustomerApi;
import com.codecodify.crm.core.modules.customer.api.dto.CustomerStatisticsDto;
import com.codecodify.crm.core.modules.inquiry.api.InquiryApi;
import com.codecodify.crm.core.modules.inquiry.api.dto.InquiryStatisticsDto;
import com.codecodify.crm.core.modules.opportunity.api.OpportunityApi;
import com.codecodify.crm.core.modules.opportunity.api.dto.OpportunityStatisticsDto;
import com.codecodify.crm.core.modules.order.api.OrderApi;
import com.codecodify.crm.core.modules.order.api.dto.OrderStatisticsDto;
import com.codecodify.crm.core.modules.receipt.api.ReceiptApi;
import com.codecodify.crm.core.modules.receipt.api.dto.ReceiptStatisticsDto;
import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.DashboardQuery;
import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.DashboardView;
import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.ReceivableItemView;
import com.codecodify.crm.core.modules.system.api.role.PermissionChecker;
import com.codecodify.crm.core.modules.system.api.user.UserApi;
import com.codecodify.crm.core.modules.system.api.user.UserDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link DashboardApplicationService} 卡片组合、比率与应收换算、默认区间及缺权限卡片处理单元测试。
 */
class DashboardApplicationServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-30T08:00:00Z");
    private static final Instant START = NOW.minus(Duration.ofDays(7));

    private final InquiryApi inquiryApi = mock(InquiryApi.class);
    private final OpportunityApi opportunityApi = mock(OpportunityApi.class);
    private final OrderApi orderApi = mock(OrderApi.class);
    private final ReceiptApi receiptApi = mock(ReceiptApi.class);
    private final CustomerApi customerApi = mock(CustomerApi.class);
    private final UserApi userApi = mock(UserApi.class);
    private final PermissionChecker permissionChecker = mock(PermissionChecker.class);
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    private DashboardApplicationService dashboardService;

    @BeforeEach
    void setUp() {
        dashboardService = new DashboardApplicationService(
                inquiryApi, opportunityApi, orderApi, receiptApi, customerApi,
                userApi, permissionChecker, clock);
        when(permissionChecker.hasPermission(anyString())).thenReturn(true);
        when(userApi.getUsers(any())).thenReturn(List.of(
                new UserDto(10L, "sales_a", "业务甲", 100L, null, null, 0),
                new UserDto(20L, "sales_b", " ", 100L, null, null, 0)));
    }

    @Test
    void composesEveryCardAndCalculatesRatesReceivableAndRankingNames() {
        when(inquiryApi.getStatistics(START, NOW)).thenReturn(
                new InquiryStatisticsDto(10L, 2L, 6L, 3L, 4L, new BigDecimal("5400.000")));
        when(opportunityApi.getStatistics(START, NOW)).thenReturn(new OpportunityStatisticsDto(
                List.of(
                        new OpportunityStatisticsDto.StageFunnel(
                                "REQUIREMENT_CONFIRM", "USD", 2L,
                                new BigDecimal("1000.0000"), new BigDecimal("100.0000")),
                        new OpportunityStatisticsDto.StageFunnel(
                                "NEGOTIATION", "USD", 1L,
                                new BigDecimal("500.0000"), new BigDecimal("350.0000"))),
                3L, 1L));
        when(orderApi.getStatistics(START, NOW, 10)).thenReturn(new OrderStatisticsDto(
                List.of(new OrderStatisticsDto.CurrencyAmount("USD", 2L, new BigDecimal("3000.0000"))),
                List.of(
                        new OrderStatisticsDto.CurrencyAmount("USD", 1L, new BigDecimal("1500.0000")),
                        new OrderStatisticsDto.CurrencyAmount("EUR", 1L, new BigDecimal("1000.0000"))),
                List.of(new OrderStatisticsDto.OwnerAmount(10L, 2L, new BigDecimal("3000.0000")))));
        when(receiptApi.getStatistics(START, NOW, 10)).thenReturn(new ReceiptStatisticsDto(
                List.of(new ReceiptStatisticsDto.CurrencyAmount("USD", 1L, new BigDecimal("500.0000"))),
                List.of(new ReceiptStatisticsDto.CurrencyAmount("USD", 1L, new BigDecimal("500.0000"))),
                List.of(new ReceiptStatisticsDto.OwnerAmount(20L, 1L, new BigDecimal("500.0000")))));
        when(customerApi.getStatistics(START, NOW, 10)).thenReturn(new CustomerStatisticsDto(
                5L,
                List.of(new CustomerStatisticsDto.LevelCount("A", 1L),
                        new CustomerStatisticsDto.LevelCount("B", 4L)),
                // 负责人为空的两条客户在公海，不应出现在人员排行里
                List.of(new CustomerStatisticsDto.OwnerCount(10L, 3L),
                        new CustomerStatisticsDto.OwnerCount(null, 2L))));

        DashboardView view = dashboardService.getDashboard(new DashboardQuery(START, NOW, 10));

        assertThat(view.startTime()).isEqualTo(START);
        assertThat(view.endTime()).isEqualTo(NOW);
        assertThat(view.inquiry().permitted()).isTrue();
        // 10 条新建、2 条忽略 -> 8 条有效询盘（排除已忽略）；有效率 6/10；转化率 3/6；平均首响 5400 秒 = 1.50 小时
        assertThat(view.inquiry().data().effectiveInquiryCount()).isEqualTo(8L);
        assertThat(view.inquiry().data().validRate()).isEqualByComparingTo("60.00");
        assertThat(view.inquiry().data().conversionRate()).isEqualByComparingTo("50.00");
        assertThat(view.inquiry().data().avgFirstReplyHours()).isEqualByComparingTo("1.50");

        assertThat(view.opportunity().permitted()).isTrue();
        assertThat(view.opportunity().data().stages()).hasSize(2);
        assertThat(view.opportunity().data().stages().getFirst().weightedAmount()).isEqualByComparingTo("100.0000");
        // 赢单 3、输单 1 -> 赢单率 75%
        assertThat(view.opportunity().data().winRate()).isEqualByComparingTo("75.00");

        assertThat(view.orderPerformance().permitted()).isTrue();
        assertThat(view.orderPerformance().data().periodApprovedOrders()).hasSize(1);
        assertThat(view.orderPerformance().data().orderAmountRanking()).singleElement().satisfies(item -> {
            assertThat(item.ownerUserId()).isEqualTo(10L);
            assertThat(item.ownerUserName()).isEqualTo("业务甲");
            assertThat(item.amount()).isEqualByComparingTo("3000.0000");
        });

        assertThat(view.receipt().permitted()).isTrue();
        // 昵称为空白的负责人回退显示账号名
        assertThat(view.receipt().data().receiptAmountRanking()).singleElement()
                .satisfies(item -> assertThat(item.ownerUserName()).isEqualTo("sales_b"));

        // 应收按币种分别计算：USD 1500 - 500 = 1000；EUR 只有订单没有回款 -> 1000
        assertThat(view.receivable().permitted()).isTrue();
        assertThat(view.receivable().data().items()).extracting(ReceivableItemView::currency)
                .containsExactly("EUR", "USD");
        assertThat(view.receivable().data().items().getLast().outstandingOrderAmount()).isEqualByComparingTo("1500.0000");
        assertThat(view.receivable().data().items().getLast().receivedAmount()).isEqualByComparingTo("500.0000");
        assertThat(view.receivable().data().items().getLast().receivableAmount()).isEqualByComparingTo("1000.0000");
        assertThat(view.receivable().data().items().getFirst().receivedAmount()).isEqualByComparingTo("0");

        assertThat(view.customer().permitted()).isTrue();
        assertThat(view.customer().data().newCustomerCount()).isEqualTo(5L);
        assertThat(view.customer().data().levelDistribution()).hasSize(2);
        assertThat(view.customer().data().newCustomerRanking()).singleElement().satisfies(item -> {
            assertThat(item.ownerUserId()).isEqualTo(10L);
            assertThat(item.count()).isEqualTo(3L);
        });
    }

    @Test
    void appliesDefaultTimeRangeAndClampsRankingLimit() {
        dashboardService.getDashboard(null);

        // 未传任何条件：结束时间取当前时刻，开始时间取结束时间前 30 天
        Instant expectedStart = NOW.minus(Duration.ofDays(30));
        verify(inquiryApi).getStatistics(expectedStart, NOW);
        verify(orderApi).getStatistics(expectedStart, NOW, 10);

        // 只传结束时间在 40 天前的开始时间：结束时间取当前时刻
        dashboardService.getDashboard(new DashboardQuery(NOW.minus(Duration.ofDays(40)), null, 500));
        verify(orderApi).getStatistics(NOW.minus(Duration.ofDays(40)), NOW, 100);

        // 只传开始时间且晚于当前时刻：补出默认结束时间后开始时间不早于结束时间，拒绝
        assertThatThrownBy(() -> dashboardService.getDashboard(new DashboardQuery(NOW.plus(Duration.ofDays(1)), null, 10)))
                .isInstanceOf(InvalidParameterException.class);
        // 显式传入开始时间不早于结束时间
        assertThatThrownBy(() -> dashboardService.getDashboard(new DashboardQuery(NOW, NOW, 10)))
                .isInstanceOf(InvalidParameterException.class);
    }

    @Test
    void marksOnlyTheAffectedCardsDeniedWhenPermissionIsMissingOrInterceptorRejects() {
        when(permissionChecker.hasPermission("receipt:receipt:query")).thenReturn(false);
        // 业务域查询被数据权限拦截器在 SQL 层拒绝
        when(inquiryApi.getStatistics(START, NOW)).thenThrow(new AccessDeniedException("缺少数据访问功能权限"));
        when(opportunityApi.getStatistics(START, NOW))
                .thenReturn(new OpportunityStatisticsDto(List.of(), 0L, 0L));
        when(orderApi.getStatistics(START, NOW, 10)).thenReturn(new OrderStatisticsDto(List.of(), List.of(), List.of()));
        when(customerApi.getStatistics(START, NOW, 10))
                .thenReturn(new CustomerStatisticsDto(0L, List.of(), List.of()));

        DashboardView view = dashboardService.getDashboard(new DashboardQuery(START, NOW, 10));

        assertThat(view.inquiry().permitted()).isFalse();
        assertThat(view.inquiry().data()).isNull();
        assertThat(view.receipt().permitted()).isFalse();
        // 应收要同时看到订单与回款，回款无权查看时应收同样不给出
        assertThat(view.receivable().permitted()).isFalse();
        // 其余卡片不受影响
        assertThat(view.opportunity().permitted()).isTrue();
        assertThat(view.opportunity().data().winRate()).isNull();
        assertThat(view.orderPerformance().permitted()).isTrue();
        assertThat(view.customer().permitted()).isTrue();
        // 缺少回款查询权限时不发起回款查询，也不需要再查负责人姓名
        verifyNoInteractions(receiptApi);
        verifyNoInteractions(userApi);
    }

    @Test
    void returnsZeroRatesInsteadOfFailingWhenThereIsNoData() {
        when(inquiryApi.getStatistics(START, NOW)).thenReturn(new InquiryStatisticsDto(0L, 0L, 0L, 0L, 0L, null));
        when(opportunityApi.getStatistics(START, NOW))
                .thenReturn(new OpportunityStatisticsDto(List.of(), 0L, 0L));
        when(orderApi.getStatistics(START, NOW, 10)).thenReturn(new OrderStatisticsDto(List.of(), List.of(), List.of()));
        when(receiptApi.getStatistics(START, NOW, 10)).thenReturn(new ReceiptStatisticsDto(List.of(), List.of(), List.of()));
        when(customerApi.getStatistics(START, NOW, 10))
                .thenReturn(new CustomerStatisticsDto(0L, List.of(), List.of()));

        DashboardView view = dashboardService.getDashboard(new DashboardQuery(START, NOW, 10));

        // 分母为 0 时比率返回空，而不是抛异常或给出 0%
        assertThat(view.inquiry().data().validRate()).isNull();
        assertThat(view.inquiry().data().conversionRate()).isNull();
        assertThat(view.inquiry().data().avgFirstReplyHours()).isNull();
        assertThat(view.opportunity().data().winRate()).isNull();
        assertThat(view.receivable().permitted()).isTrue();
        assertThat(view.receivable().data().items()).isEmpty();
        assertThat(Arrays.asList(view.inquiry(), view.opportunity(), view.orderPerformance(),
                view.receipt(), view.receivable(), view.customer()))
                .allSatisfy(card -> assertThat(card.permitted()).isTrue());
        // 没有任何排行数据时不需要查询负责人姓名
        verifyNoInteractions(userApi);
    }
}

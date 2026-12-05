package com.codecodify.crm.core.modules.statistics.dashboard.application;

import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.activity.api.ActivityApi;
import com.codecodify.crm.core.modules.activity.api.dto.FollowUpStatisticsDto;
import com.codecodify.crm.core.modules.customer.api.CustomerApi;
import com.codecodify.crm.core.modules.customer.api.dto.CustomerPoolStatisticsDto;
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
import com.codecodify.crm.core.modules.system.api.currency.CurrencyApi;
import com.codecodify.crm.core.modules.system.api.currency.CurrencyConfigDto;
import com.codecodify.crm.core.modules.system.api.currency.ExchangeRateDto;
import com.codecodify.crm.core.modules.system.api.dept.DeptApi;
import com.codecodify.crm.core.modules.system.api.dept.DeptDto;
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
 * {@link DashboardApplicationService} 的卡片组合单元测试：主币种折算与合计、应收换算、比率、名称填充，
 * 以及默认区间、缺权限卡片、业务域拒绝访问时的隔离。
 */
class DashboardApplicationServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-30T08:00:00Z");
    private static final Instant START = NOW.minus(Duration.ofDays(7));
    private static final CurrencyConfigDto CNY_WITH_RATES = new CurrencyConfigDto("CNY", List.of(
            new ExchangeRateDto("EUR", new BigDecimal("7.800000")),
            new ExchangeRateDto("USD", new BigDecimal("7.100000"))));

    private final InquiryApi inquiryApi = mock(InquiryApi.class);
    private final OpportunityApi opportunityApi = mock(OpportunityApi.class);
    private final OrderApi orderApi = mock(OrderApi.class);
    private final ReceiptApi receiptApi = mock(ReceiptApi.class);
    private final CustomerApi customerApi = mock(CustomerApi.class);
    private final ActivityApi activityApi = mock(ActivityApi.class);
    private final CurrencyApi currencyApi = mock(CurrencyApi.class);
    private final UserApi userApi = mock(UserApi.class);
    private final DeptApi deptApi = mock(DeptApi.class);
    private final PermissionChecker permissionChecker = mock(PermissionChecker.class);
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    private DashboardApplicationService dashboardService;

    @BeforeEach
    void setUp() {
        dashboardService = new DashboardApplicationService(
                inquiryApi, opportunityApi, orderApi, receiptApi, customerApi,
                activityApi, currencyApi, userApi, deptApi, permissionChecker, clock);
        when(permissionChecker.hasPermission(anyString())).thenReturn(true);
        when(userApi.getUsers(any())).thenReturn(List.of(
                new UserDto(10L, "sales_a", "业务甲", 100L, null, null, 0),
                new UserDto(20L, "sales_b", " ", 100L, null, null, 0)));
        when(deptApi.getDepts(any())).thenReturn(List.of(new DeptDto(300L, 100L, "销售一部", null, 0)));
    }

    @Test
    void composesEveryCardAndConvertsAmountsToMainCurrency() {
        when(currencyApi.getCurrencyConfig()).thenReturn(CNY_WITH_RATES);
        when(inquiryApi.getStatistics(START, NOW)).thenReturn(new InquiryStatisticsDto(
                10L, 2L, 6L, 3L, 4L, new BigDecimal("90000.000"), new BigDecimal("5400.000"), 4L));
        when(opportunityApi.getStatistics(START, NOW)).thenReturn(new OpportunityStatisticsDto(
                List.of(
                        new OpportunityStatisticsDto.StageFunnel(
                                "REQUIREMENT_CONFIRM", "USD", 2L,
                                new BigDecimal("1000.0000"), new BigDecimal("100.0000")),
                        new OpportunityStatisticsDto.StageFunnel(
                                "NEGOTIATION", "USD", 1L,
                                new BigDecimal("500.0000"), new BigDecimal("350.0000")),
                        // 没有维护固定汇率的币种不折算
                        new OpportunityStatisticsDto.StageFunnel(
                                "NEGOTIATION", "GBP", 1L,
                                new BigDecimal("200.0000"), new BigDecimal("100.0000")),
                        // 主币种自身恒按 1 折算
                        new OpportunityStatisticsDto.StageFunnel(
                                "QUOTED", "CNY", 1L,
                                new BigDecimal("300.0000"), new BigDecimal("300.0000"))),
                3L, 1L));
        when(orderApi.getStatistics(START, NOW, 10)).thenReturn(new OrderStatisticsDto(
                List.of(new OrderStatisticsDto.CurrencyAmount("USD", 2L, new BigDecimal("3000.0000"), new BigDecimal("21300.00"))),
                List.of(
                        new OrderStatisticsDto.CurrencyAmount("USD", 1L, new BigDecimal("1500.0000"), new BigDecimal("10650.00")),
                        new OrderStatisticsDto.CurrencyAmount("EUR", 1L, new BigDecimal("1000.0000"), new BigDecimal("7800.00"))),
                List.of(new OrderStatisticsDto.OwnerAmount(10L, 2L, new BigDecimal("3000.0000"))),
                List.of(new OrderStatisticsDto.DeptAmount(300L, 1L, new BigDecimal("12000.00")),
                        new OrderStatisticsDto.DeptAmount(null, 1L, new BigDecimal("9300.00")))));
        when(receiptApi.getStatistics(START, NOW, 10)).thenReturn(new ReceiptStatisticsDto(
                List.of(new ReceiptStatisticsDto.CurrencyAmount("USD", 1L, new BigDecimal("500.0000"), new BigDecimal("3550.00"))),
                List.of(new ReceiptStatisticsDto.CurrencyAmount("USD", 1L, new BigDecimal("500.0000"), new BigDecimal("3550.00"))),
                List.of(new ReceiptStatisticsDto.OwnerAmount(20L, 1L, new BigDecimal("500.0000")))));
        when(customerApi.getStatistics(START, NOW, 10)).thenReturn(new CustomerStatisticsDto(
                5L,
                List.of(new CustomerStatisticsDto.LevelCount("A", 1L),
                        new CustomerStatisticsDto.LevelCount("B", 4L)),
                // 负责人为空的两条客户在公海，不应出现在人员排行里
                List.of(new CustomerStatisticsDto.OwnerCount(10L, 3L),
                        new CustomerStatisticsDto.OwnerCount(null, 2L)),
                List.of(new CustomerStatisticsDto.LabelCount("DE", 3L),
                        new CustomerStatisticsDto.LabelCount(null, 2L)),
                List.of(new CustomerStatisticsDto.LabelCount("EXHIBITION", 5L))));
        when(customerApi.getPoolStatistics(START, NOW))
                .thenReturn(new CustomerPoolStatisticsDto(4L, 3L, 1L, 2L, 1L));
        when(activityApi.getFollowUpStatistics(START, NOW)).thenReturn(new FollowUpStatisticsDto(4L, 3L));

        DashboardView view = dashboardService.getDashboard(new DashboardQuery(START, NOW, 10));

        assertThat(view.startTime()).isEqualTo(START);
        assertThat(view.endTime()).isEqualTo(NOW);
        assertThat(view.mainCurrency()).isEqualTo("CNY");

        // 10 条新建、2 条忽略 -> 8 条有效询盘；有效率 6/10；转化率 3/6；工作时间的平均首响 5400 秒 = 1.50 小时
        assertThat(view.inquiry().permitted()).isTrue();
        assertThat(view.inquiry().data().effectiveInquiryCount()).isEqualTo(8L);
        assertThat(view.inquiry().data().validRate()).isEqualByComparingTo("60.00");
        assertThat(view.inquiry().data().conversionRate()).isEqualByComparingTo("50.00");
        assertThat(view.inquiry().data().avgFirstReplyWorkingSeconds()).isEqualByComparingTo("5400.000");
        assertThat(view.inquiry().data().avgFirstReplyWorkingHours()).isEqualByComparingTo("1.50");
        assertThat(view.inquiry().data().avgFirstReplySeconds()).isEqualByComparingTo("90000.000");
        assertThat(view.inquiry().data().avgFirstReplySampleCount()).isEqualTo(4L);

        // 漏斗：USD 按固定汇率 7.1 折算并标注所用汇率，GBP 未维护汇率不折算，CNY 是主币种按 1 折算
        assertThat(view.opportunity().permitted()).isTrue();
        assertThat(view.opportunity().data().stages()).hasSize(4);
        var usdStage = view.opportunity().data().stages().getFirst();
        assertThat(usdStage.exchangeRate()).isEqualByComparingTo("7.1");
        assertThat(usdStage.mainCurrencyExpectedAmount()).isEqualByComparingTo("7100");
        assertThat(usdStage.mainCurrencyWeightedAmount()).isEqualByComparingTo("710");
        assertThat(view.opportunity().data().stages().get(2).mainCurrencyExpectedAmount()).isNull();
        assertThat(view.opportunity().data().stages().get(2).exchangeRate()).isNull();
        assertThat(view.opportunity().data().stages().get(3).mainCurrencyExpectedAmount()).isEqualByComparingTo("300");
        // 合计只累计已折算的行：(1000 + 500) × 7.1 + 300；(100 + 350) × 7.1 + 300
        assertThat(view.opportunity().data().mainCurrencyExpectedAmount()).isEqualByComparingTo("10950");
        assertThat(view.opportunity().data().mainCurrencyWeightedAmount()).isEqualByComparingTo("3495");
        assertThat(view.opportunity().data().unconvertedCurrencies()).containsExactly("GBP");
        // 赢单 3、输单 1 -> 赢单率 75%
        assertThat(view.opportunity().data().winRate()).isEqualByComparingTo("75.00");

        assertThat(view.orderPerformance().permitted()).isTrue();
        assertThat(view.orderPerformance().data().periodApprovedOrders()).singleElement().satisfies(item -> {
            assertThat(item.amount()).isEqualByComparingTo("3000.0000");
            assertThat(item.mainCurrencyAmount()).isEqualByComparingTo("21300.00");
        });
        assertThat(view.orderPerformance().data().mainCurrencyTotalAmount()).isEqualByComparingTo("21300.00");
        assertThat(view.orderPerformance().data().orderAmountRanking()).singleElement().satisfies(item -> {
            assertThat(item.ownerUserId()).isEqualTo(10L);
            assertThat(item.ownerUserName()).isEqualTo("业务甲");
            assertThat(item.amount()).isEqualByComparingTo("3000.0000");
        });
        // 按业绩归属部门统计：部门名称来自部门接口，未设置部门的订单归为一组
        assertThat(view.orderPerformance().data().deptAmountRanking()).hasSize(2);
        assertThat(view.orderPerformance().data().deptAmountRanking().getFirst().deptId()).isEqualTo(300L);
        assertThat(view.orderPerformance().data().deptAmountRanking().getFirst().deptName()).isEqualTo("销售一部");
        assertThat(view.orderPerformance().data().deptAmountRanking().getFirst().amount()).isEqualByComparingTo("12000.00");
        assertThat(view.orderPerformance().data().deptAmountRanking().getLast().deptId()).isNull();
        assertThat(view.orderPerformance().data().deptAmountRanking().getLast().deptName()).isNull();

        assertThat(view.receipt().permitted()).isTrue();
        assertThat(view.receipt().data().mainCurrencyTotalAmount()).isEqualByComparingTo("3550.00");
        // 昵称为空白的负责人回退显示账号名
        assertThat(view.receipt().data().receiptAmountRanking()).singleElement()
                .satisfies(item -> assertThat(item.ownerUserName()).isEqualTo("sales_b"));

        // 应收按币种分别计算：USD 1500 - 500 = 1000；EUR 只有订单没有回款 -> 1000；主币种口径下两边各自折算后再相减
        assertThat(view.receivable().permitted()).isTrue();
        assertThat(view.receivable().data().items()).extracting(ReceivableItemView::currency)
                .containsExactly("EUR", "USD");
        assertThat(view.receivable().data().items().getLast().outstandingOrderAmount()).isEqualByComparingTo("1500.0000");
        assertThat(view.receivable().data().items().getLast().receivedAmount()).isEqualByComparingTo("500.0000");
        assertThat(view.receivable().data().items().getLast().receivableAmount()).isEqualByComparingTo("1000.0000");
        assertThat(view.receivable().data().items().getLast().mainCurrencyReceivableAmount()).isEqualByComparingTo("7100.00");
        assertThat(view.receivable().data().items().getFirst().receivedAmount()).isEqualByComparingTo("0");
        assertThat(view.receivable().data().items().getFirst().mainCurrencyReceivableAmount()).isEqualByComparingTo("7800.00");
        assertThat(view.receivable().data().mainCurrencyTotalAmount()).isEqualByComparingTo("14900.00");

        assertThat(view.customer().permitted()).isTrue();
        assertThat(view.customer().data().newCustomerCount()).isEqualTo(5L);
        assertThat(view.customer().data().levelDistribution()).hasSize(2);
        assertThat(view.customer().data().newCustomerRanking()).singleElement().satisfies(item -> {
            assertThat(item.ownerUserId()).isEqualTo(10L);
            assertThat(item.count()).isEqualTo(3L);
        });
        // 客户画像：国家、来源分布原样带出，未填写的分组 label 为空
        assertThat(view.customer().data().countryDistribution()).extracting(item -> item.label())
                .containsExactly("DE", null);
        assertThat(view.customer().data().sourceDistribution()).singleElement()
                .satisfies(item -> assertThat(item.label()).isEqualTo("EXHIBITION"));

        assertThat(view.poolTurnover().permitted()).isTrue();
        assertThat(view.poolTurnover().data().recycledCount()).isEqualTo(4L);
        assertThat(view.poolTurnover().data().claimedCount()).isEqualTo(2L);
        assertThat(view.poolTurnover().data().claimedThenDealtCount()).isEqualTo(1L);

        // 跟进完成率：4 个到期计划、完成 3 个 -> 75%
        assertThat(view.followUpCompletion().permitted()).isTrue();
        assertThat(view.followUpCompletion().data().dueCount()).isEqualTo(4L);
        assertThat(view.followUpCompletion().data().doneCount()).isEqualTo(3L);
        assertThat(view.followUpCompletion().data().completionRate()).isEqualByComparingTo("75.00");
    }

    @Test
    void appliesDefaultTimeRangeAndClampsRankingLimit() {
        dashboardService.getDashboard(null);

        // 未传任何条件：结束时间取当前时刻，开始时间取结束时间前 30 天
        Instant expectedStart = NOW.minus(Duration.ofDays(30));
        verify(inquiryApi).getStatistics(expectedStart, NOW);
        verify(orderApi).getStatistics(expectedStart, NOW, 10);
        verify(customerApi).getPoolStatistics(expectedStart, NOW);
        verify(activityApi).getFollowUpStatistics(expectedStart, NOW);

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
    void marksOnlyTheAffectedCardsDeniedWhenPermissionIsMissingOrDomainRejects() {
        when(permissionChecker.hasPermission("receipt:receipt:query")).thenReturn(false);
        when(permissionChecker.hasPermission("activity:follow-up:query")).thenReturn(false);
        // 业务域查询被数据权限拦截器在 SQL 层拒绝
        when(inquiryApi.getStatistics(START, NOW)).thenThrow(new AccessDeniedException("缺少数据访问功能权限"));
        when(opportunityApi.getStatistics(START, NOW))
                .thenReturn(new OpportunityStatisticsDto(List.of(), 0L, 0L));
        when(orderApi.getStatistics(START, NOW, 10)).thenReturn(new OrderStatisticsDto(List.of(), List.of(), List.of(), List.of()));
        when(customerApi.getStatistics(START, NOW, 10))
                .thenReturn(new CustomerStatisticsDto(0L, List.of(), List.of(), List.of(), List.of()));
        // 客户概览能查，但公海周转的统计被客户域拒绝
        when(customerApi.getPoolStatistics(START, NOW)).thenThrow(new AccessDeniedException("缺少数据访问功能权限"));

        DashboardView view = dashboardService.getDashboard(new DashboardQuery(START, NOW, 10));

        assertThat(view.inquiry().permitted()).isFalse();
        assertThat(view.inquiry().data()).isNull();
        assertThat(view.receipt().permitted()).isFalse();
        // 应收要同时看到订单与回款，回款无权查看时应收同样不给出
        assertThat(view.receivable().permitted()).isFalse();
        // 公海周转与客户概览各自隔离：周转被拒绝不影响客户概览
        assertThat(view.customer().permitted()).isTrue();
        assertThat(view.poolTurnover().permitted()).isFalse();
        assertThat(view.poolTurnover().data()).isNull();
        assertThat(view.followUpCompletion().permitted()).isFalse();
        // 其余卡片不受影响
        assertThat(view.opportunity().permitted()).isTrue();
        assertThat(view.opportunity().data().winRate()).isNull();
        assertThat(view.orderPerformance().permitted()).isTrue();
        // 缺少查询权限时不发起对应业务域的查询
        verifyNoInteractions(receiptApi);
        verifyNoInteractions(activityApi);
    }

    @Test
    void returnsEmptyRatesAndNoMainCurrencyLabelWhenThereIsNoDataOrSetting() {
        // 企业还没有设置主币种
        when(currencyApi.getCurrencyConfig()).thenReturn(new CurrencyConfigDto(null, List.of()));
        when(inquiryApi.getStatistics(START, NOW))
                .thenReturn(new InquiryStatisticsDto(0L, 0L, 0L, 0L, 0L, null, null, 0L));
        when(opportunityApi.getStatistics(START, NOW)).thenReturn(new OpportunityStatisticsDto(
                List.of(new OpportunityStatisticsDto.StageFunnel(
                        "QUOTED", "USD", 1L, new BigDecimal("100.0000"), new BigDecimal("50.0000"))),
                0L, 0L));
        when(orderApi.getStatistics(START, NOW, 10)).thenReturn(new OrderStatisticsDto(List.of(), List.of(), List.of(), List.of()));
        when(receiptApi.getStatistics(START, NOW, 10)).thenReturn(new ReceiptStatisticsDto(List.of(), List.of(), List.of()));
        when(customerApi.getStatistics(START, NOW, 10))
                .thenReturn(new CustomerStatisticsDto(0L, List.of(), List.of(), List.of(), List.of()));
        when(customerApi.getPoolStatistics(START, NOW))
                .thenReturn(new CustomerPoolStatisticsDto(0L, 0L, 0L, 0L, 0L));
        when(activityApi.getFollowUpStatistics(START, NOW)).thenReturn(new FollowUpStatisticsDto(0L, 0L));

        DashboardView view = dashboardService.getDashboard(new DashboardQuery(START, NOW, 10));

        // 主币种未设置：没有币种标签，商机也没有固定汇率可用，金额保持原币种
        assertThat(view.mainCurrency()).isNull();
        assertThat(view.opportunity().data().mainCurrencyExpectedAmount()).isEqualByComparingTo("0");
        assertThat(view.opportunity().data().unconvertedCurrencies()).containsExactly("USD");
        assertThat(view.opportunity().data().stages().getFirst().exchangeRate()).isNull();
        // 分母为 0 时比率返回空，而不是抛异常或给出 0%
        assertThat(view.inquiry().data().validRate()).isNull();
        assertThat(view.inquiry().data().conversionRate()).isNull();
        assertThat(view.inquiry().data().avgFirstReplyWorkingHours()).isNull();
        assertThat(view.inquiry().data().avgFirstReplyHours()).isNull();
        assertThat(view.opportunity().data().winRate()).isNull();
        assertThat(view.receivable().permitted()).isTrue();
        assertThat(view.receivable().data().items()).isEmpty();
        assertThat(view.receivable().data().mainCurrencyTotalAmount()).isEqualByComparingTo("0");
        assertThat(view.orderPerformance().data().mainCurrencyTotalAmount()).isEqualByComparingTo("0");
        assertThat(view.followUpCompletion().permitted()).isTrue();
        assertThat(view.followUpCompletion().data().completionRate()).isNull();
        assertThat(Arrays.asList(view.inquiry(), view.opportunity(), view.orderPerformance(),
                view.receipt(), view.receivable(), view.customer(), view.poolTurnover(), view.followUpCompletion()))
                .allSatisfy(card -> assertThat(card.permitted()).isTrue());
        // 没有任何排行数据时不需要查询负责人姓名与部门名称
        verifyNoInteractions(userApi);
        verifyNoInteractions(deptApi);
    }
}

package com.codecodify.crm.core.modules.statistics.dashboard.application;

import com.codecodify.crm.core.modules.activity.api.dto.FollowUpStatisticsDto;
import com.codecodify.crm.core.modules.customer.api.dto.CustomerPoolStatisticsDto;
import com.codecodify.crm.core.modules.customer.api.dto.CustomerStatisticsDto;
import com.codecodify.crm.core.modules.inquiry.api.dto.InquiryStatisticsDto;
import com.codecodify.crm.core.modules.opportunity.api.dto.OpportunityStatisticsDto;
import com.codecodify.crm.core.modules.order.api.dto.OrderStatisticsDto;
import com.codecodify.crm.core.modules.receipt.api.dto.ReceiptStatisticsDto;
import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.CurrencyAmountItemView;
import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.CustomerOverviewView;
import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.DeptRankingItemView;
import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.FollowUpCompletionView;
import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.InquiryOverviewView;
import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.LabelCountItemView;
import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.LevelCountItemView;
import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.OpportunityFunnelView;
import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.OrderPerformanceView;
import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.OwnerRankingItemView;
import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.PoolTurnoverView;
import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.ReceivableItemView;
import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.ReceivableView;
import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.ReceiptSummaryView;
import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.StageFunnelItemView;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 看板卡片组装：把各业务域的只读统计结果换算成看板视图——比率、主币种折算与合计、应收计算、排行名称填充。
 * 全部是无状态的方法，不发起任何查询。
 */
final class DashboardCardAssembler {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final BigDecimal SECONDS_PER_HOUR = BigDecimal.valueOf(3_600);
    private static final int RATE_SCALE = 2;
    private static final BigDecimal ZERO = BigDecimal.ZERO;

    private DashboardCardAssembler() {
    }

    static InquiryOverviewView toInquiryOverview(InquiryStatisticsDto dto) {
        return new InquiryOverviewView(
                dto.createdCount(),
                dto.ignoredCount(),
                dto.createdCount() - dto.ignoredCount(),
                dto.validCount(),
                percent(dto.validCount(), dto.createdCount()),
                dto.convertedCount(),
                percent(dto.convertedCount(), dto.validCount()),
                dto.repliedCount(),
                dto.avgFirstReplyWorkingSeconds(),
                toHours(dto.avgFirstReplyWorkingSeconds()),
                dto.avgFirstReplySeconds(),
                toHours(dto.avgFirstReplySeconds()),
                dto.workingTimeSampleCount());
    }

    /** 漏斗的每一行按固定汇率折算到主币种；没有汇率的币种不计入合计，并在卡片上列出来。 */
    static OpportunityFunnelView toOpportunityFunnel(OpportunityStatisticsDto dto, MainCurrencyConversion conversion) {
        List<StageFunnelItemView> stages = new ArrayList<>();
        Set<String> unconvertedCurrencies = new TreeSet<>();
        BigDecimal expectedTotal = ZERO;
        BigDecimal weightedTotal = ZERO;
        for (OpportunityStatisticsDto.StageFunnel item : dto.funnel()) {
            Optional<BigDecimal> rate = conversion.rateOf(item.currency());
            BigDecimal expectedInMain = null;
            BigDecimal weightedInMain = null;
            if (rate.isPresent()) {
                expectedInMain = nvl(item.expectedAmount()).multiply(rate.get());
                weightedInMain = nvl(item.weightedAmount()).multiply(rate.get());
                expectedTotal = expectedTotal.add(expectedInMain);
                weightedTotal = weightedTotal.add(weightedInMain);
            } else {
                unconvertedCurrencies.add(item.currency());
            }
            stages.add(new StageFunnelItemView(
                    item.stage(), item.currency(), item.opportunityCount(),
                    item.expectedAmount(), item.weightedAmount(),
                    rate.orElse(null), expectedInMain, weightedInMain));
        }
        return new OpportunityFunnelView(
                stages, dto.wonCount(), dto.lostCount(),
                percent(dto.wonCount(), dto.wonCount() + dto.lostCount()),
                expectedTotal, weightedTotal, List.copyOf(unconvertedCurrencies));
    }

    static OrderPerformanceView toOrderPerformance(
            OrderStatisticsDto dto, Map<Long, String> userNames, Map<Long, String> deptNames) {
        List<CurrencyAmountItemView> orders = dto.periodApprovedOrders().stream()
                .map(item -> new CurrencyAmountItemView(
                        item.currency(), item.count(), item.amount(), item.mainCurrencyAmount()))
                .toList();
        List<OwnerRankingItemView> ranking = dto.orderAmountRanking().stream()
                .map(item -> toOwnerRankingItem(item.ownerUserId(), item.count(), item.mainCurrencyAmount(), userNames))
                .toList();
        List<DeptRankingItemView> deptRanking = dto.performanceDeptAmounts().stream()
                .map(item -> new DeptRankingItemView(
                        item.deptId(),
                        item.deptId() == null ? null : deptNames.get(item.deptId()),
                        item.count(),
                        item.mainCurrencyAmount()))
                .toList();
        return new OrderPerformanceView(
                orders, sumOf(orders, CurrencyAmountItemView::mainCurrencyAmount), ranking, deptRanking);
    }

    static ReceiptSummaryView toReceiptSummary(ReceiptStatisticsDto dto, Map<Long, String> userNames) {
        List<CurrencyAmountItemView> receipts = dto.periodApprovedReceipts().stream()
                .map(item -> new CurrencyAmountItemView(
                        item.currency(), item.count(), item.amount(), item.mainCurrencyAmount()))
                .toList();
        List<OwnerRankingItemView> ranking = dto.receiptAmountRanking().stream()
                .map(item -> toOwnerRankingItem(item.ownerUserId(), item.count(), item.mainCurrencyAmount(), userNames))
                .toList();
        return new ReceiptSummaryView(
                receipts, sumOf(receipts, CurrencyAmountItemView::mainCurrencyAmount), ranking);
    }

    /** 应收 = 期末未结订单金额 − 期末累计已回款金额；原币与主币种各算一遍，主币种口径下两边各自按单据汇率折算后再相减。 */
    static ReceivableView toReceivable(OrderStatisticsDto order, ReceiptStatisticsDto receipt) {
        Map<String, OrderStatisticsDto.CurrencyAmount> outstanding = indexByCurrency(
                order.outstandingApprovedOrders(), OrderStatisticsDto.CurrencyAmount::currency);
        Map<String, ReceiptStatisticsDto.CurrencyAmount> received = indexByCurrency(
                receipt.totalReceived(), ReceiptStatisticsDto.CurrencyAmount::currency);
        Set<String> currencies = new TreeSet<>(outstanding.keySet());
        currencies.addAll(received.keySet());

        List<ReceivableItemView> items = new ArrayList<>(currencies.size());
        BigDecimal mainCurrencyTotal = ZERO;
        for (String currency : currencies) {
            BigDecimal outstandingAmount = amountOf(outstanding, currency, OrderStatisticsDto.CurrencyAmount::amount);
            BigDecimal receivedAmount = amountOf(received, currency, ReceiptStatisticsDto.CurrencyAmount::amount);
            BigDecimal outstandingInMain = amountOf(outstanding, currency,
                    OrderStatisticsDto.CurrencyAmount::mainCurrencyAmount);
            BigDecimal receivedInMain = amountOf(received, currency,
                    ReceiptStatisticsDto.CurrencyAmount::mainCurrencyAmount);
            BigDecimal mainCurrencyReceivable = outstandingInMain.subtract(receivedInMain);
            mainCurrencyTotal = mainCurrencyTotal.add(mainCurrencyReceivable);
            items.add(new ReceivableItemView(
                    currency, outstandingAmount, receivedAmount,
                    outstandingAmount.subtract(receivedAmount), mainCurrencyReceivable));
        }
        return new ReceivableView(items, mainCurrencyTotal);
    }

    static CustomerOverviewView toCustomerOverview(CustomerStatisticsDto dto, Map<Long, String> userNames) {
        List<LevelCountItemView> levelDistribution = dto.levelDistribution().stream()
                .map(item -> new LevelCountItemView(item.level(), item.count()))
                .toList();
        // 负责人为空的客户当前在公海，不计入人员排行
        List<OwnerRankingItemView> ranking = dto.newCustomerRanking().stream()
                .filter(item -> item.ownerUserId() != null)
                .map(item -> toOwnerRankingItem(item.ownerUserId(), item.count(), BigDecimal.valueOf(item.count()), userNames))
                .toList();
        return new CustomerOverviewView(
                dto.newCustomerCount(),
                levelDistribution,
                ranking,
                toLabelCounts(dto.countryDistribution()),
                toLabelCounts(dto.sourceDistribution()));
    }

    static PoolTurnoverView toPoolTurnover(CustomerPoolStatisticsDto dto) {
        return new PoolTurnoverView(
                dto.recycledCount(), dto.autoRecycledCount(), dto.putBackCount(),
                dto.claimedCount(), dto.claimedThenDealtCount());
    }

    static FollowUpCompletionView toFollowUpCompletion(FollowUpStatisticsDto dto) {
        return new FollowUpCompletionView(dto.dueCount(), dto.doneCount(), percent(dto.doneCount(), dto.dueCount()));
    }

    private static List<LabelCountItemView> toLabelCounts(List<CustomerStatisticsDto.LabelCount> counts) {
        return counts.stream()
                .map(item -> new LabelCountItemView(item.label(), item.count()))
                .toList();
    }

    private static OwnerRankingItemView toOwnerRankingItem(
            long ownerUserId, long count, BigDecimal amount, Map<Long, String> userNames) {
        return new OwnerRankingItemView(ownerUserId, userNames.get(ownerUserId), count, amount);
    }

    private static <T> Map<String, T> indexByCurrency(List<T> amounts, Function<T, String> currencyOf) {
        return amounts.stream().collect(Collectors.toMap(
                currencyOf, Function.identity(), (first, _) -> first, TreeMap::new));
    }

    private static <T> BigDecimal amountOf(Map<String, T> byCurrency, String currency, Function<T, BigDecimal> amountOf) {
        return Optional.ofNullable(byCurrency.get(currency)).map(amountOf).map(DashboardCardAssembler::nvl).orElse(ZERO);
    }

    private static BigDecimal sumOf(List<CurrencyAmountItemView> amounts, Function<CurrencyAmountItemView, BigDecimal> amountOf) {
        return amounts.stream().map(amountOf).map(DashboardCardAssembler::nvl).reduce(ZERO, BigDecimal::add);
    }

    private static BigDecimal nvl(BigDecimal value) {
        return value == null ? ZERO : value;
    }

    /** 百分比，保留两位小数；分母为 0 时返回空。 */
    static BigDecimal percent(long part, long total) {
        if (total <= 0L) {
            return null;
        }
        return BigDecimal.valueOf(part)
                .multiply(HUNDRED)
                .divide(BigDecimal.valueOf(total), RATE_SCALE, RoundingMode.HALF_UP);
    }

    private static BigDecimal toHours(BigDecimal seconds) {
        if (seconds == null) {
            return null;
        }
        return seconds.divide(SECONDS_PER_HOUR, RATE_SCALE, RoundingMode.HALF_UP);
    }
}

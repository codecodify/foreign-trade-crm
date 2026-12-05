package com.codecodify.crm.core.modules.statistics.dashboard.application;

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
import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.CardView;
import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.CurrencyAmountItemView;
import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.CustomerOverviewView;
import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.DashboardQuery;
import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.DashboardView;
import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.InquiryOverviewView;
import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.LevelCountItemView;
import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.OpportunityFunnelView;
import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.OrderPerformanceView;
import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.OwnerRankingItemView;
import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.ReceivableItemView;
import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.ReceableView;
import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.ReceiptSummaryView;
import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.StageFunnelItemView;
import com.codecodify.crm.core.modules.system.api.role.PermissionChecker;
import com.codecodify.crm.core.modules.system.api.user.UserApi;
import com.codecodify.crm.core.modules.system.api.user.UserDto;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * 基础看板应用服务：
 * 逐张卡片判断当前用户是否具备对应业务域的查询权限并调用其只读统计方法，再完成比率换算、应收计算与排行姓名填充。
 * 各业务域的统计只返回当前用户数据范围内的记录，本服务不接触任何业务表。
 */
@Service
@RequiredArgsConstructor
public class DashboardApplicationService {

    /** 未传开始时间时的默认统计区间长度。 */
    static final Duration DEFAULT_RANGE = Duration.ofDays(30);

    private static final String PERM_INQUIRY_QUERY = "inquiry:inquiry:query";
    private static final String PERM_OPPORTUNITY_QUERY = "opportunity:opportunity:query";
    private static final String PERM_ORDER_QUERY = "order:order:query";
    private static final String PERM_RECEIPT_QUERY = "receipt:receipt:query";
    private static final String PERM_CUSTOMER_QUERY = "customer:customer:query";

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final BigDecimal SECONDS_PER_HOUR = BigDecimal.valueOf(3_600);
    private static final int RATE_SCALE = 2;
    private static final BigDecimal ZERO_AMOUNT = BigDecimal.ZERO;

    private final InquiryApi inquiryApi;
    private final OpportunityApi opportunityApi;
    private final OrderApi orderApi;
    private final ReceiptApi receiptApi;
    private final CustomerApi customerApi;
    private final UserApi userApi;
    private final PermissionChecker permissionChecker;
    private final Clock clock;

    /** 查询基础看板：未传结束时间取当前时刻，未传开始时间取结束时间前 30 天。 */
    public DashboardView getDashboard(DashboardQuery query) {
        boolean hasQuery = query != null;
        Instant endTime = hasQuery && query.endTime() != null ? query.endTime() : clock.instant();
        Instant startTime = hasQuery && query.startTime() != null
                ? query.startTime()
                : endTime.minus(DEFAULT_RANGE);
        int rankingLimit = hasQuery ? query.rankingLimit() : DashboardQuery.DEFAULT_RANKING_LIMIT;
        // 补齐默认值后再校验一次：开始时间必须早于结束时间，排行条数在允许范围内
        DashboardQuery effective = new DashboardQuery(startTime, endTime, rankingLimit);
        Instant start = effective.startTime();
        Instant end = effective.endTime();
        int limit = effective.rankingLimit();

        Optional<InquiryStatisticsDto> inquiry = loadIfPermitted(
                PERM_INQUIRY_QUERY, () -> inquiryApi.getStatistics(start, end));
        Optional<OpportunityStatisticsDto> opportunity = loadIfPermitted(
                PERM_OPPORTUNITY_QUERY, () -> opportunityApi.getStatistics(start, end));
        Optional<OrderStatisticsDto> order = loadIfPermitted(
                PERM_ORDER_QUERY, () -> orderApi.getStatistics(start, end, limit));
        Optional<ReceiptStatisticsDto> receipt = loadIfPermitted(
                PERM_RECEIPT_QUERY, () -> receiptApi.getStatistics(start, end, limit));
        Optional<CustomerStatisticsDto> customer = loadIfPermitted(
                PERM_CUSTOMER_QUERY, () -> customerApi.getStatistics(start, end, limit));

        Map<Long, String> userNames = resolveUserNames(collectRankingOwnerIds(order, receipt, customer));

        // 应收要同时用到订单与回款两边的数字，缺任何一边的查询权限都不给出
        CardView<ReceableView> receivable = order.isPresent() && receipt.isPresent()
                ? CardView.of(toReceivable(order.get(), receipt.get()))
                : CardView.denied();

        return new DashboardView(
                start,
                end,
                toCard(inquiry, DashboardApplicationService::toInquiryOverview),
                toCard(opportunity, DashboardApplicationService::toOpportunityFunnel),
                toCard(order, dto -> toOrderPerformance(dto, userNames)),
                toCard(receipt, dto -> toReceiptSummary(dto, userNames)),
                receivable,
                toCard(customer, dto -> toCustomerOverview(dto, userNames)));
    }

    /**
     * 当前用户具备指定功能权限时才调用对应业务域的统计，不具备时不发起查询。
     * 数据权限拦截器仍可能在 SQL 层拒绝查询，这类拒绝同样只让对应卡片按无权查看处理。
     */
    private <T> Optional<T> loadIfPermitted(String requiredPermission, Supplier<T> loader) {
        if (!permissionChecker.hasPermission(requiredPermission)) {
            return Optional.empty();
        }
        try {
            return Optional.ofNullable(loader.get());
        } catch (AccessDeniedException _) {
            return Optional.empty();
        }
    }

    private static <T, R> CardView<R> toCard(Optional<T> statistics, Function<T, R> mapper) {
        return statistics
                .map(dto -> CardView.<R>of(mapper.apply(dto)))
                .orElseGet(CardView::denied);
    }

    private static InquiryOverviewView toInquiryOverview(InquiryStatisticsDto dto) {
        return new InquiryOverviewView(
                dto.createdCount(),
                dto.ignoredCount(),
                dto.createdCount() - dto.ignoredCount(),
                dto.validCount(),
                percent(dto.validCount(), dto.createdCount()),
                dto.convertedCount(),
                percent(dto.convertedCount(), dto.validCount()),
                dto.repliedCount(),
                dto.avgFirstReplySeconds(),
                toHours(dto.avgFirstReplySeconds()));
    }

    private static OpportunityFunnelView toOpportunityFunnel(OpportunityStatisticsDto dto) {
        List<StageFunnelItemView> stages = dto.funnel().stream()
                .map(item -> new StageFunnelItemView(
                        item.stage(), item.currency(), item.opportunityCount(),
                        item.expectedAmount(), item.weightedAmount()))
                .toList();
        return new OpportunityFunnelView(
                stages, dto.wonCount(), dto.lostCount(), percent(dto.wonCount(), dto.wonCount() + dto.lostCount()));
    }

    private static OrderPerformanceView toOrderPerformance(OrderStatisticsDto dto, Map<Long, String> userNames) {
        List<CurrencyAmountItemView> periodApprovedOrders = dto.periodApprovedOrders().stream()
                .map(item -> new CurrencyAmountItemView(item.currency(), item.count(), item.amount()))
                .toList();
        List<OwnerRankingItemView> ranking = dto.orderAmountRanking().stream()
                .map(item -> toRankingItem(item.ownerUserId(), item.count(), item.mainCurrencyAmount(), userNames))
                .toList();
        return new OrderPerformanceView(periodApprovedOrders, ranking);
    }

    private static ReceiptSummaryView toReceiptSummary(ReceiptStatisticsDto dto, Map<Long, String> userNames) {
        List<CurrencyAmountItemView> periodApprovedReceipts = dto.periodApprovedReceipts().stream()
                .map(item -> new CurrencyAmountItemView(item.currency(), item.count(), item.amount()))
                .toList();
        List<OwnerRankingItemView> ranking = dto.receiptAmountRanking().stream()
                .map(item -> toRankingItem(item.ownerUserId(), item.count(), item.mainCurrencyAmount(), userNames))
                .toList();
        return new ReceiptSummaryView(periodApprovedReceipts, ranking);
    }

    private static CustomerOverviewView toCustomerOverview(CustomerStatisticsDto dto, Map<Long, String> userNames) {
        List<LevelCountItemView> levelDistribution = dto.levelDistribution().stream()
                .map(item -> new LevelCountItemView(item.level(), item.count()))
                .toList();
        // 负责人为空的客户当前在公海，不计入人员排行
        List<OwnerRankingItemView> ranking = dto.newCustomerRanking().stream()
                .filter(item -> item.ownerUserId() != null)
                .map(item -> toRankingItem(item.ownerUserId(), item.count(), BigDecimal.valueOf(item.count()), userNames))
                .toList();
        return new CustomerOverviewView(dto.newCustomerCount(), levelDistribution, ranking);
    }

    private static ReceableView toReceivable(OrderStatisticsDto order, ReceiptStatisticsDto receipt) {
        Map<String, BigDecimal> outstanding = order.outstandingApprovedOrders().stream()
                .collect(Collectors.toMap(
                        OrderStatisticsDto.CurrencyAmount::currency, OrderStatisticsDto.CurrencyAmount::amount,
                        (first, _) -> first, TreeMap::new));
        Map<String, BigDecimal> received = receipt.totalReceived().stream()
                .collect(Collectors.toMap(
                        ReceiptStatisticsDto.CurrencyAmount::currency, ReceiptStatisticsDto.CurrencyAmount::amount,
                        (first, _) -> first, TreeMap::new));
        Set<String> currencies = new TreeSet<>(outstanding.keySet());
        currencies.addAll(received.keySet());
        List<ReceivableItemView> items = currencies.stream()
                .map(currency -> {
                    BigDecimal outstandingAmount = outstanding.getOrDefault(currency, ZERO_AMOUNT);
                    BigDecimal receivedAmount = received.getOrDefault(currency, ZERO_AMOUNT);
                    return new ReceivableItemView(
                            currency, outstandingAmount, receivedAmount, outstandingAmount.subtract(receivedAmount));
                })
                .toList();
        return new ReceableView(items);
    }

    private static OwnerRankingItemView toRankingItem(
            long ownerUserId, long count, BigDecimal amount, Map<Long, String> userNames) {
        return new OwnerRankingItemView(ownerUserId, userNames.get(ownerUserId), count, amount);
    }

    private static Set<Long> collectRankingOwnerIds(
            Optional<OrderStatisticsDto> order,
            Optional<ReceiptStatisticsDto> receipt,
            Optional<CustomerStatisticsDto> customer) {
        Set<Long> ownerIds = new HashSet<>();
        order.ifPresent(dto -> dto.orderAmountRanking()
                .forEach(item -> ownerIds.add(item.ownerUserId())));
        receipt.ifPresent(dto -> dto.receiptAmountRanking()
                .forEach(item -> ownerIds.add(item.ownerUserId())));
        customer.ifPresent(dto -> dto.newCustomerRanking().stream()
                .map(CustomerStatisticsDto.OwnerCount::ownerUserId)
                .filter(Objects::nonNull)
                .forEach(ownerIds::add));
        return ownerIds;
    }

    private Map<Long, String> resolveUserNames(Set<Long> userIds) {
        if (userIds.isEmpty()) {
            return Map.of();
        }
        return userApi.getUsers(userIds).stream()
                .collect(Collectors.toMap(
                        UserDto::id,
                        user -> user.nickname() != null && !user.nickname().isBlank()
                                ? user.nickname()
                                : user.username(),
                        (first, _) -> first));
    }

    /** 百分比，保留两位小数；分母为 0 时返回空。 */
    private static BigDecimal percent(long part, long total) {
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

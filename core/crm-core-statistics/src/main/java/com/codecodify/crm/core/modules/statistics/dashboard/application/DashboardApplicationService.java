package com.codecodify.crm.core.modules.statistics.dashboard.application;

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
import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.CardView;
import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.DashboardQuery;
import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.DashboardView;
import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.ReceivableView;
import com.codecodify.crm.core.modules.system.api.currency.CurrencyApi;
import com.codecodify.crm.core.modules.system.api.dept.DeptApi;
import com.codecodify.crm.core.modules.system.api.dept.DeptDto;
import com.codecodify.crm.core.modules.system.api.role.PermissionChecker;
import com.codecodify.crm.core.modules.system.api.user.UserApi;
import com.codecodify.crm.core.modules.system.api.user.UserDto;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * 基础看板应用服务：确定统计区间，逐张卡片判断当前用户是否具备对应业务域的查询权限并调用其只读统计方法，
 * 再把结果、主币种设置和人员部门名称交给 {@link DashboardCardAssembler} 组装成卡片。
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
    private static final String PERM_FOLLOW_UP_QUERY = "activity:follow-up:query";

    private final InquiryApi inquiryApi;
    private final OpportunityApi opportunityApi;
    private final OrderApi orderApi;
    private final ReceiptApi receiptApi;
    private final CustomerApi customerApi;
    private final ActivityApi activityApi;
    private final CurrencyApi currencyApi;
    private final UserApi userApi;
    private final DeptApi deptApi;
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
        // 公海周转与客户概览用同一个查询权限；归属流水表不会被拦截器自动过滤，范围由客户域按这个权限显式限定
        Optional<CustomerPoolStatisticsDto> poolTurnover = loadIfPermitted(
                PERM_CUSTOMER_QUERY, () -> customerApi.getPoolStatistics(start, end));
        Optional<FollowUpStatisticsDto> followUp = loadIfPermitted(
                PERM_FOLLOW_UP_QUERY, () -> activityApi.getFollowUpStatistics(start, end));

        MainCurrencyConversion conversion = MainCurrencyConversion.from(currencyApi.getCurrencyConfig());
        Map<Long, String> userNames = resolveUserNames(collectRankingOwnerIds(order, receipt, customer));
        Map<Long, String> deptNames = resolveDeptNames(order);

        // 应收要同时用到订单与回款两边的数字，缺任何一边的查询权限都不给出
        CardView<ReceivableView> receivable = order.isPresent() && receipt.isPresent()
                ? CardView.of(DashboardCardAssembler.toReceivable(order.get(), receipt.get()))
                : CardView.denied();

        return new DashboardView(
                start,
                end,
                conversion.mainCurrency(),
                toCard(inquiry, DashboardCardAssembler::toInquiryOverview),
                toCard(opportunity, dto -> DashboardCardAssembler.toOpportunityFunnel(dto, conversion)),
                toCard(order, dto -> DashboardCardAssembler.toOrderPerformance(dto, userNames, deptNames)),
                toCard(receipt, dto -> DashboardCardAssembler.toReceiptSummary(dto, userNames)),
                receivable,
                toCard(customer, dto -> DashboardCardAssembler.toCustomerOverview(dto, userNames)),
                toCard(poolTurnover, DashboardCardAssembler::toPoolTurnover),
                toCard(followUp, DashboardCardAssembler::toFollowUpCompletion));
    }

    /**
     * 当前用户具备指定功能权限时才调用对应业务域的统计，不具备时不发起查询。
     * 数据权限拦截器或业务域仍可能在查询时拒绝访问，这类拒绝同样只让对应卡片按无权查看处理。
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

    private Map<Long, String> resolveDeptNames(Optional<OrderStatisticsDto> order) {
        Set<Long> deptIds = new HashSet<>();
        order.ifPresent(dto -> dto.performanceDeptAmounts().stream()
                .map(OrderStatisticsDto.DeptAmount::deptId)
                .filter(Objects::nonNull)
                .forEach(deptIds::add));
        if (deptIds.isEmpty()) {
            return Map.of();
        }
        return deptApi.getDepts(deptIds).stream()
                .collect(Collectors.toMap(
                        DeptDto::id,
                        dept -> dept.name() == null ? "" : dept.name(),
                        (first, _) -> first));
    }
}

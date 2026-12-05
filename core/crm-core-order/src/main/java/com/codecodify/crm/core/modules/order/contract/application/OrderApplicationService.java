package com.codecodify.crm.core.modules.order.contract.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.customer.api.CustomerApi;
import com.codecodify.crm.core.modules.customer.api.dto.CustomerDto;
import com.codecodify.crm.core.modules.opportunity.api.OpportunityApi;
import com.codecodify.crm.core.modules.order.OrderErrorCodes;
import com.codecodify.crm.core.modules.order.api.OrderReferenceDeleteGuard;
import com.codecodify.crm.core.modules.order.contract.application.dto.OrderAdvanceStatusCommand;
import com.codecodify.crm.core.modules.order.contract.application.dto.OrderCreateCommand;
import com.codecodify.crm.core.modules.order.contract.application.dto.OrderCreateFromQuotationCommand;
import com.codecodify.crm.core.modules.order.contract.application.dto.OrderItemCommand;
import com.codecodify.crm.core.modules.order.contract.application.dto.OrderItemView;
import com.codecodify.crm.core.modules.order.contract.application.dto.OrderPageQuery;
import com.codecodify.crm.core.modules.order.contract.application.dto.OrderPageView;
import com.codecodify.crm.core.modules.order.contract.application.dto.OrderStatisticsView;
import com.codecodify.crm.core.modules.order.contract.application.dto.OrderTransferCommand;
import com.codecodify.crm.core.modules.order.contract.application.dto.OrderUpdateCommand;
import com.codecodify.crm.core.modules.order.contract.application.dto.OrderView;
import com.codecodify.crm.core.modules.order.contract.application.port.OrderQueryPort;
import com.codecodify.crm.core.modules.order.contract.domain.model.Order;
import com.codecodify.crm.core.modules.order.contract.domain.model.OrderApprovalStatus;
import com.codecodify.crm.core.modules.order.contract.domain.model.OrderFulfillmentStatus;
import com.codecodify.crm.core.modules.order.contract.domain.model.OrderIncoterm;
import com.codecodify.crm.core.modules.order.contract.domain.model.OrderItem;
import com.codecodify.crm.core.modules.order.contract.domain.model.OrderItems;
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
import com.codecodify.crm.core.modules.quotation.api.dto.PricingCalculationInput;
import com.codecodify.crm.core.modules.quotation.api.dto.PricingCalculationResult;
import com.codecodify.crm.core.modules.quotation.api.dto.QuotationDto;
import com.codecodify.crm.core.modules.system.api.user.UserApi;
import com.codecodify.crm.core.modules.system.api.user.UserDto;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 外贸销售订单与合同（{@code crm_order}）应用服务：
 * 承接销售订单直接新建、从已批准报价单/PI 一键转化生成订单、草稿编辑、提交审批、
 * 主管审批通过（联动客户成交与商机赢单）、审批驳回、撤回至草稿、确认并锁定订单、
 * 按外贸履约状态矩阵流转（待确认 → 已确认锁定 → 生产中 → 待出运 → 已出运 → 已完成/已取消）、
 * 负责人转移与删除保护。
 */
@Service
@RequiredArgsConstructor
public class OrderApplicationService {

    private static final String PERM_ORDER_QUERY = "order:order:query";
    private static final String PERM_ORDER_UPDATE = "order:order:update";
    private static final String PERM_ORDER_DELETE = "order:order:delete";
    private static final String PERM_ORDER_SUBMIT = "order:order:submit";
    private static final String PERM_ORDER_APPROVE = "order:order:approve";
    private static final String PERM_ORDER_CONFIRM = "order:order:confirm";
    private static final String PERM_ORDER_ADVANCE = "order:order:advance-status";
    private static final String PERM_ORDER_CANCEL = "order:order:cancel";
    private static final String PERM_ORDER_TRANSFER = "order:order:transfer";

    /** 供看板使用的排行最大条数。 */
    static final int MAX_RANKING_LIMIT = 100;

    private final OrderRepository orderRepository;
    private final OrderQueryPort orderQueries;
    private final List<OrderReferenceDeleteGuard> deleteGuards;
    private final PricingCalculator pricingCalculator;
    private final OrderAccessAuthorizer accessAuthorizer;
    private final CustomerApi customerApi;
    private final OpportunityApi opportunityApi;
    private final QuotationApi quotationApi;
    private final ProductApi productApi;
    private final UserApi userApi;
    private final OrderAuditOperatorResolver operatorResolver;
    private final OrderWriteTransactions writeTransactions;
    private final Clock clock;

    /** 直接新建外贸销售订单草稿。 */
    public long createOrder(OrderCreateCommand command) {
        Objects.requireNonNull(command, "OrderCreateCommand 不能为空");
        // 校验与写入都放在同一个写事务内，按“客户 → 商机 → 报价单 → 产品（ID 升序）”顺序先锁父行，最后写订单与明细
        return writeTransactions.required(() -> {
            accessAuthorizer.lockPrivateCustomer(command.customerId());
            accessAuthorizer.lockAndValidateOpportunityIfPresent(command.customerId(), command.opportunityId());
            accessAuthorizer.lockAndValidateQuotationIfPresent(command.customerId(), command.quotationId());
            accessAuthorizer.validateContactIfPresent(command.customerId(), command.contactId());
            OrderOwnership ownership = accessAuthorizer.resolveOrderOwnership(
                    command.ownerUserId(), command.performanceOwnerUserId());

            OrderItems domainItems = evaluateAndBuildItems(command.items());
            Instant now = clock.instant();
            LocalDate effectiveOrderDate = command.orderDate() != null
                    ? command.orderDate()
                    : LocalDate.ofInstant(now, ZoneOffset.UTC);
            OrderIncoterm incoterm = OrderIncoterm.fromCodeOrDefault(command.incoterm());

            OrderTermsAndPricing termsAndPricing = calculateTermsAndPricing(
                    command.currency(),
                    command.exchangeRate(),
                    incoterm,
                    command.paymentTerms(),
                    effectiveOrderDate,
                    command.deliveryDate(),
                    command.discountPercent(),
                    command.freightAmount(),
                    command.insuranceAmount(),
                    domainItems);

            String orderNo = (command.orderNo() != null && !command.orderNo().isBlank())
                    ? Order.normalizeOrderNo(command.orderNo())
                    : generateDefaultOrderNo(now);

            Order order = Order.createDraft(
                    orderNo,
                    command.title(),
                    command.customerId(),
                    command.opportunityId(),
                    command.quotationId(),
                    command.contactId(),
                    termsAndPricing,
                    ownership,
                    command.remark());

            return persistNewOrder(order, domainItems, now);
        });
    }

    /** 从已批准、已发送、客户已确认或已转 PI 的报价单一键生成销售订单草稿。 */
    public long createOrderFromQuotation(OrderCreateFromQuotationCommand command) {
        Objects.requireNonNull(command, "OrderCreateFromQuotationCommand 不能为空");
        // 先普通读取报价单拿到 customerId 与 opportunityId，再在写事务内严格按“客户 → 商机 → 报价单 → 产品（ID 升序）”加锁
        QuotationDto preRead = quotationApi.getQuotation(command.quotationId())
                .orElseThrow(() -> new BusinessException(OrderErrorCodes.ORDER_QUOTATION_NOT_CONVERTIBLE));

        return writeTransactions.required(() -> {
            CustomerDto customer = accessAuthorizer.lockPrivateCustomer(preRead.customerId());
            accessAuthorizer.lockAndValidateOpportunityIfPresent(preRead.customerId(), preRead.opportunityId());
            QuotationDto quotation = accessAuthorizer.lockAndValidateQuotationIfPresent(
                    preRead.customerId(), command.quotationId());
            accessAuthorizer.validateContactIfPresent(quotation.customerId(), quotation.contactId());

            OrderOwnership ownership = accessAuthorizer.resolveOrderOwnership(
                    quotation.ownerUserId(), command.performanceOwnerUserId());

            List<OrderItemCommand> itemCommands = quotation.items().stream()
                    .map(i -> new OrderItemCommand(i.productId(), i.quantity(), i.unitPrice(), i.remark()))
                    .toList();
            OrderItems domainItems = evaluateAndBuildItems(itemCommands);

            Instant now = clock.instant();
            LocalDate effectiveOrderDate = command.orderDate() != null
                    ? command.orderDate()
                    : LocalDate.ofInstant(now, ZoneOffset.UTC);
            OrderIncoterm incoterm = OrderIncoterm.fromCodeOrDefault(quotation.incoterm());

            OrderTermsAndPricing termsAndPricing = calculateTermsAndPricing(
                    quotation.currency(),
                    quotation.exchangeRate(),
                    incoterm,
                    command.paymentTerms(),
                    effectiveOrderDate,
                    command.deliveryDate(),
                    quotation.discountPercent(),
                    quotation.freightAmount(),
                    quotation.insuranceAmount(),
                    domainItems);

            String orderNo = (command.orderNo() != null && !command.orderNo().isBlank())
                    ? Order.normalizeOrderNo(command.orderNo())
                    : generateDefaultOrderNo(now);
            String title = (command.title() != null && !command.title().isBlank())
                    ? command.title()
                    : customer.name() + " 销售订单 (" + quotation.quoteNo() + ")";
            String remark = command.remark() != null ? command.remark() : quotation.remark();

            Order order = Order.createDraft(
                    orderNo,
                    title,
                    quotation.customerId(),
                    quotation.opportunityId(),
                    quotation.id(),
                    quotation.contactId(),
                    termsAndPricing,
                    ownership,
                    remark);

            return persistNewOrder(order, domainItems, now);
        });
    }

    /** 修改草稿或已驳回状态的销售订单（已确认锁定的订单严禁修改）。 */
    public boolean updateOrder(OrderUpdateCommand command) {
        Objects.requireNonNull(command, "OrderUpdateCommand 不能为空");
        OrderIncoterm incoterm = OrderIncoterm.fromCodeOrDefault(command.incoterm());

        return writeTransactions.required(() -> {
            // 销售订单所属客户不可改动：先普通读取拿到客户 ID 并做读权限预检，再按“商机 → 报价单 → 产品（ID 升序）→ 订单自身”顺序加锁
            var existing = orderQueries.getOrder(command.id())
                    .orElseThrow(() -> new BusinessException(OrderErrorCodes.ORDER_NOT_FOUND));
            accessAuthorizer.checkReadable(existing, PERM_ORDER_UPDATE);
            accessAuthorizer.lockAndValidateOpportunityIfPresent(existing.customerId(), command.opportunityId());
            accessAuthorizer.lockAndValidateQuotationIfPresent(existing.customerId(), command.quotationId());
            OrderItems domainItems = evaluateAndBuildItems(command.items());

            Order order = orderRepository.lockById(command.id())
                    .orElseThrow(() -> new BusinessException(OrderErrorCodes.ORDER_NOT_FOUND));
            accessAuthorizer.checkWritable(order, PERM_ORDER_UPDATE);
            order.assertNotLocked();
            order.approvalStatus().assertEditable();

            accessAuthorizer.validatePrivateCustomer(order.customerId());
            accessAuthorizer.validateContactIfPresent(order.customerId(), command.contactId());

            LocalDate effectiveOrderDate = command.orderDate() != null
                    ? command.orderDate()
                    : order.orderDate();
            OrderTermsAndPricing nextTermsAndPricing = calculateTermsAndPricing(
                    command.currency() != null ? command.currency() : order.currency(),
                    command.exchangeRate() != null ? command.exchangeRate() : order.exchangeRate(),
                    incoterm,
                    command.paymentTerms(),
                    effectiveOrderDate,
                    command.deliveryDate(),
                    command.discountPercent(),
                    command.freightAmount(),
                    command.insuranceAmount(),
                    domainItems);

            order.updateDraftOrRejected(
                    command.title(),
                    command.opportunityId(),
                    command.quotationId(),
                    command.contactId(),
                    nextTermsAndPricing,
                    command.remark());

            Instant now = clock.instant();
            long operator = operatorResolver.resolve();
            orderRepository.replaceItems(order.persistedId(), domainItems, operator, now);
            if (!order.changes().isEmpty()) {
                if (!orderRepository.update(order, operator, now)) {
                    throw new BusinessException(OrderErrorCodes.ORDER_NOT_FOUND);
                }
            }
            return true;
        });
    }

    /** 提交销售订单进入审批中状态。 */
    public OrderApprovalStatus submitOrder(long id) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        return writeTransactions.required(() -> {
            Order order = orderRepository.lockById(id)
                    .orElseThrow(() -> new BusinessException(OrderErrorCodes.ORDER_NOT_FOUND));
            accessAuthorizer.checkWritable(order, PERM_ORDER_SUBMIT);
            order.submit();
            if (!orderRepository.update(order, operatorResolver.resolve(), clock.instant())) {
                throw new BusinessException(OrderErrorCodes.ORDER_NOT_FOUND);
            }
            return order.approvalStatus();
        });
    }

    /**
     * 主管或老板审批通过销售订单：
     * 同事务调用 {@link CustomerApi#markCustomerDealt} 将客户置为已成交（自动升至至少 B 级并豁免公海未成交回收），
     * 若关联了商机则调用 {@link OpportunityApi#markOpportunityWonIfOpen} 自动推进商机为赢单。
     */
    public void approveOrder(long id) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        long approverId = accessAuthorizer.currentOperatorUserId();
        var preRead = orderQueries.getOrder(id)
                .orElseThrow(() -> new BusinessException(OrderErrorCodes.ORDER_NOT_FOUND));
        accessAuthorizer.checkReadable(preRead, PERM_ORDER_APPROVE);

        writeTransactions.required(() -> {
            // 按“客户行 → 商机行（若有）→ 订单行”的固定顺序加锁，与客户/商机/订单的其他写操作保持一致
            accessAuthorizer.lockPrivateCustomer(preRead.customerId());
            if (preRead.opportunityId() != null) {
                accessAuthorizer.lockAndValidateOpportunityIfPresent(preRead.customerId(), preRead.opportunityId());
            }
            Order order = orderRepository.lockById(id)
                    .orElseThrow(() -> new BusinessException(OrderErrorCodes.ORDER_NOT_FOUND));
            accessAuthorizer.checkWritable(order, PERM_ORDER_APPROVE);
            Instant now = clock.instant();
            order.approve(approverId, now);
            if (!orderRepository.update(order, operatorResolver.resolve(), now)) {
                throw new BusinessException(OrderErrorCodes.ORDER_NOT_FOUND);
            }
            customerApi.markCustomerDealt(order.customerId());
            if (order.opportunityId() != null) {
                opportunityApi.markOpportunityWonIfOpen(order.opportunityId());
            }
        });
    }

    /** 主管或老板审批驳回销售订单（必填驳回原因）。 */
    public void rejectOrder(long id, String rejectReason) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        long approverId = accessAuthorizer.currentOperatorUserId();
        writeTransactions.required(() -> {
            Order order = orderRepository.lockById(id)
                    .orElseThrow(() -> new BusinessException(OrderErrorCodes.ORDER_NOT_FOUND));
            accessAuthorizer.checkWritable(order, PERM_ORDER_APPROVE);
            Instant now = clock.instant();
            order.reject(approverId, rejectReason, now);
            if (!orderRepository.update(order, operatorResolver.resolve(), now)) {
                throw new BusinessException(OrderErrorCodes.ORDER_NOT_FOUND);
            }
        });
    }

    /** 将审批中或已通过但尚未确认锁定的销售订单撤回至草稿状态（有下游回款引用或已确认锁定时禁止撤回）。 */
    public void withdrawOrder(long id) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        writeTransactions.required(() -> {
            Order order = orderRepository.lockById(id)
                    .orElseThrow(() -> new BusinessException(OrderErrorCodes.ORDER_NOT_FOUND));
            accessAuthorizer.checkWritable(order, PERM_ORDER_SUBMIT);
            if (deleteGuards.stream().anyMatch(guard -> guard.hasActiveReferenceForUpdate(id))) {
                throw new BusinessException(OrderErrorCodes.ORDER_REFERENCED_BY_BIZ);
            }
            order.withdrawToDraft();
            if (!orderRepository.update(order, operatorResolver.resolve(), clock.instant())) {
                throw new BusinessException(OrderErrorCodes.ORDER_NOT_FOUND);
            }
        });
    }

    /** 确认并锁定已审批通过的销售订单（进入 CONFIRMED 状态且 locked = true，锁定后不可再修改、撤回或删除）。 */
    public void confirmOrder(long id) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        writeTransactions.required(() -> {
            Order order = orderRepository.lockById(id)
                    .orElseThrow(() -> new BusinessException(OrderErrorCodes.ORDER_NOT_FOUND));
            accessAuthorizer.checkWritable(order, PERM_ORDER_CONFIRM);
            Instant now = clock.instant();
            order.confirmAndLock(now);
            if (!orderRepository.update(order, operatorResolver.resolve(), now)) {
                throw new BusinessException(OrderErrorCodes.ORDER_NOT_FOUND);
            }
        });
    }

    /** 按外贸状态流转矩阵推进已确认订单的履约状态（生产中 → 待出运 → 已出运 → 已完成）。 */
    public void advanceFulfillmentStatus(OrderAdvanceStatusCommand command) {
        Objects.requireNonNull(command, "OrderAdvanceStatusCommand 不能为空");
        OrderFulfillmentStatus target = OrderFulfillmentStatus.fromName(command.targetFulfillmentStatus());
        writeTransactions.required(() -> {
            Order order = orderRepository.lockById(command.id())
                    .orElseThrow(() -> new BusinessException(OrderErrorCodes.ORDER_NOT_FOUND));
            accessAuthorizer.checkWritable(order, PERM_ORDER_ADVANCE);
            Instant now = clock.instant();
            order.advanceFulfillmentStatus(target, now);
            if (!orderRepository.update(order, operatorResolver.resolve(), now)) {
                throw new BusinessException(OrderErrorCodes.ORDER_NOT_FOUND);
            }
        });
    }

    /** 取消尚未完成且无下游回款引用的销售订单（必填取消原因）。 */
    public void cancelOrder(long id, String cancelReason) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        writeTransactions.required(() -> {
            Order order = orderRepository.lockById(id)
                    .orElseThrow(() -> new BusinessException(OrderErrorCodes.ORDER_NOT_FOUND));
            accessAuthorizer.checkWritable(order, PERM_ORDER_CANCEL);
            if (deleteGuards.stream().anyMatch(guard -> guard.hasActiveReferenceForUpdate(id))) {
                throw new BusinessException(OrderErrorCodes.ORDER_REFERENCED_BY_BIZ);
            }
            Instant now = clock.instant();
            order.cancel(cancelReason, now);
            if (!orderRepository.update(order, operatorResolver.resolve(), now)) {
                throw new BusinessException(OrderErrorCodes.ORDER_NOT_FOUND);
            }
        });
    }

    /** 转移未终态销售订单的负责人（可选是否同步转移业绩归属人）。 */
    public void transferOrder(OrderTransferCommand command) {
        Objects.requireNonNull(command, "OrderTransferCommand 不能为空");
        var targetOwner = accessAuthorizer.validateActiveUser(command.targetOwnerUserId());
        writeTransactions.required(() -> {
            Order order = orderRepository.lockById(command.id())
                    .orElseThrow(() -> new BusinessException(OrderErrorCodes.ORDER_NOT_FOUND));
            accessAuthorizer.checkWritable(order, PERM_ORDER_TRANSFER);
            order.fulfillmentStatus().assertCancellable();
            order.transferOwnership(
                    targetOwner.userId(),
                    targetOwner.deptId(),
                    command.alsoTransferPerformance());
            if (!order.changes().isEmpty()) {
                if (!orderRepository.update(order, operatorResolver.resolve(), clock.instant())) {
                    throw new BusinessException(OrderErrorCodes.ORDER_NOT_FOUND);
                }
            }
        });
    }

    /** 逻辑删除草稿或已驳回且未锁定的销售订单（校验无下游回款或回款计划引用）。 */
    public void deleteOrder(long id) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        writeTransactions.required(() -> {
            Order order = orderRepository.lockById(id)
                    .orElseThrow(() -> new BusinessException(OrderErrorCodes.ORDER_NOT_FOUND));
            accessAuthorizer.checkWritable(order, PERM_ORDER_DELETE);
            order.assertDeletable();
            if (deleteGuards.stream().anyMatch(guard -> guard.hasActiveReferenceForUpdate(id))) {
                throw new BusinessException(OrderErrorCodes.ORDER_REFERENCED_BY_BIZ);
            }
            Instant now = clock.instant().truncatedTo(ChronoUnit.MILLIS);
            if (!orderRepository.delete(id, operatorResolver.resolve(), now)) {
                throw new BusinessException(OrderErrorCodes.ORDER_NOT_FOUND);
            }
        });
    }

    /** 查询单个销售订单详情（含产品明细及客户/负责人/业绩归属人名称）。 */
    @Transactional(readOnly = true)
    public OrderView getOrder(long id) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        OrderView view = orderQueries.getOrder(id)
                .orElseThrow(() -> new BusinessException(OrderErrorCodes.ORDER_NOT_FOUND));
        accessAuthorizer.checkReadable(view, PERM_ORDER_QUERY);
        return enrichViews(List.of(view)).getFirst();
    }

    /** 分页查询销售订单列表。 */
    @Transactional(readOnly = true)
    public OrderPageView getOrderPage(OrderPageQuery query) {
        OrderPageQuery effective = query == null ? OrderPageQuery.defaultQuery() : query;
        if (effective.approvalStatus() != null) {
            OrderApprovalStatus.fromCode(effective.approvalStatus());
        }
        if (effective.fulfillmentStatus() != null) {
            OrderFulfillmentStatus.fromCode(effective.fulfillmentStatus());
        }
        OrderPageView page = orderQueries.getOrderPage(effective);
        if (page.items().isEmpty()) {
            return page;
        }
        return new OrderPageView(page.total(), enrichViews(page.items()));
    }

    /** 供跨模块 OrderApi 按主键查询销售订单（含产品明细）。 */
    @Transactional(readOnly = true)
    public Optional<OrderView> getOrderRaw(long id) {
        if (id <= 0L) {
            return Optional.empty();
        }
        return orderQueries.getOrder(id)
                .map(v -> enrichViews(List.of(v)).getFirst());
    }

    /** 供跨模块 OrderApi 在下游写事务内对销售订单行加排他锁并返回订单（含产品明细）。 */
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<OrderView> lockOrderRaw(long id) {
        if (id <= 0L) {
            return Optional.empty();
        }
        return orderQueries.lockOrder(id)
                .map(v -> enrichViews(List.of(v)).getFirst());
    }

    /** 供跨模块 OrderApi 汇总期内审批通过订单、期末未结订单与业绩归属人排行（供看板统计，受当前用户数据范围约束）。 */
    @Transactional(readOnly = true)
    public OrderStatisticsView getStatisticsRaw(Instant startTime, Instant endTime, int rankingLimit) {
        if (startTime == null || endTime == null || !startTime.isBefore(endTime)) {
            throw new InvalidParameterException("统计时间区间无效：startTime 必须早于 endTime");
        }
        if (rankingLimit <= 0 || rankingLimit > MAX_RANKING_LIMIT) {
            throw new InvalidParameterException("排行条数必须在 1 到 " + MAX_RANKING_LIMIT + " 之间");
        }
        return orderQueries.getStatistics(startTime, endTime, rankingLimit);
    }

    private long persistNewOrder(Order order, OrderItems domainItems, Instant now) {
        if (orderRepository.existsByOrderNo(order.orderNo(), null)) {
            throw new BusinessException(OrderErrorCodes.ORDER_NO_DUPLICATE);
        }
        long operator = operatorResolver.resolve();
        long orderId;
        try {
            orderId = orderRepository.create(order, operator, now);
        } catch (DuplicateKeyException _) {
            throw new BusinessException(OrderErrorCodes.ORDER_NO_DUPLICATE);
        }
        orderRepository.replaceItems(orderId, domainItems, operator, now);
        return orderId;
    }

    private OrderItems evaluateAndBuildItems(List<OrderItemCommand> commands) {
        if (commands == null || commands.isEmpty()) {
            throw new BusinessException(OrderErrorCodes.ORDER_ITEMS_REQUIRED);
        }
        // 先按产品 ID 升序锁产品行，再组装明细，避免产品刚被删除又写入一条引用它的订单明细
        Map<Long, ProductDto> lockedProducts = productApi.lockProducts(
                commands.stream().map(OrderItemCommand::productId).toList());
        List<OrderItem> list = new ArrayList<>(commands.size());
        for (OrderItemCommand cmd : commands) {
            ProductDto product = Optional.ofNullable(lockedProducts.get(cmd.productId()))
                    .orElseThrow(() -> new InvalidParameterException("产品不存在：" + cmd.productId()));
            BigDecimal priceForEval = cmd.unitPrice() != null ? cmd.unitPrice() : product.basePrice();
            QuotePriceEvaluationDto eval = productApi.evaluateQuotePrice(
                    product.id(), cmd.quantity(), priceForEval);
            BigDecimal effectiveUnitPrice = cmd.unitPrice() != null
                    ? eval.quotedUnitPrice()
                    : eval.recommendedUnitPrice();
            list.add(OrderItem.of(
                    product.id(),
                    product.sku(),
                    product.name(),
                    product.unit(),
                    cmd.quantity(),
                    effectiveUnitPrice,
                    cmd.remark()));
        }
        return OrderItems.of(list);
    }

    private OrderTermsAndPricing calculateTermsAndPricing(
            String currency,
            BigDecimal exchangeRate,
            OrderIncoterm incoterm,
            String paymentTerms,
            LocalDate orderDate,
            LocalDate deliveryDate,
            BigDecimal discountPercent,
            BigDecimal freightAmount,
            BigDecimal insuranceAmount,
            OrderItems domainItems) {
        String normCurrency = OrderTermsAndPricing.normalizeCurrency(currency);
        BigDecimal normRate = OrderTermsAndPricing.normalizeExchangeRate(exchangeRate);
        BigDecimal normDiscount = OrderTermsAndPricing.normalizeDiscountPercent(discountPercent);
        BigDecimal normFreight = OrderTermsAndPricing.normalizeNonNegativeAmount("freightAmount", freightAmount);
        BigDecimal normInsurance = OrderTermsAndPricing.normalizeNonNegativeAmount("insuranceAmount", insuranceAmount);

        PricingCalculationResult calcResult = pricingCalculator.calculate(new PricingCalculationInput(
                normCurrency,
                incoterm.name(),
                domainItems.itemsTotalAmount(),
                normDiscount,
                normFreight,
                normInsurance,
                false));

        return new OrderTermsAndPricing(
                normCurrency,
                normRate,
                incoterm,
                paymentTerms,
                orderDate,
                deliveryDate,
                normDiscount,
                normFreight,
                normInsurance,
                calcResult.itemsTotalAmount(),
                calcResult.totalAmount());
    }

    private static String generateDefaultOrderNo(Instant now) {
        return "SO-" + now.toEpochMilli();
    }

    private List<OrderView> enrichViews(List<OrderView> views) {
        Set<Long> orderIds = new HashSet<>();
        Set<Long> customerIds = new HashSet<>();
        Set<Long> userIds = new HashSet<>();
        for (OrderView v : views) {
            orderIds.add(v.id());
            customerIds.add(v.customerId());
            if (v.ownerUserId() > 0L) {
                userIds.add(v.ownerUserId());
            }
            if (v.performanceOwnerUserId() > 0L) {
                userIds.add(v.performanceOwnerUserId());
            }
        }
        Map<Long, List<OrderItemView>> itemsByOrder = orderQueries.findItemsByOrderIds(orderIds);
        Map<Long, String> customerNames = customerIds.isEmpty()
                ? Map.of()
                : customerApi.getCustomers(customerIds).stream()
                .collect(Collectors.toMap(CustomerDto::id, CustomerDto::name));
        Map<Long, String> userNames = userIds.isEmpty()
                ? Map.of()
                : userApi.getUsers(userIds).stream()
                .collect(Collectors.toMap(
                        UserDto::id,
                        u -> u.nickname() != null && !u.nickname().isBlank() ? u.nickname() : u.username()));

        return views.stream()
                .map(v -> v.withEnrichment(
                        customerNames.get(v.customerId()),
                        userNames.get(v.ownerUserId()),
                        userNames.get(v.performanceOwnerUserId()),
                        itemsByOrder.getOrDefault(v.id(), List.of())))
                .toList();
    }
}

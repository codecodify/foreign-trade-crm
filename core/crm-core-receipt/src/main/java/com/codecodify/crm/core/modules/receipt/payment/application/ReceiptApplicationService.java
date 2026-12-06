package com.codecodify.crm.core.modules.receipt.payment.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.customer.api.CustomerApi;
import com.codecodify.crm.core.modules.customer.api.dto.CustomerDto;
import com.codecodify.crm.core.modules.order.api.dto.OrderDto;
import com.codecodify.crm.core.modules.receipt.ReceiptErrorCodes;
import com.codecodify.crm.core.modules.receipt.payment.application.dto.ReceiptCreateCommand;
import com.codecodify.crm.core.modules.receipt.payment.application.dto.ReceiptPageQuery;
import com.codecodify.crm.core.modules.receipt.payment.application.dto.ReceiptPageView;
import com.codecodify.crm.core.modules.receipt.payment.application.dto.ReceiptPlanCreateCommand;
import com.codecodify.crm.core.modules.receipt.payment.application.dto.ReceiptPlanPageQuery;
import com.codecodify.crm.core.modules.receipt.payment.application.dto.ReceiptPlanPageView;
import com.codecodify.crm.core.modules.receipt.payment.application.dto.ReceiptPlanUpdateCommand;
import com.codecodify.crm.core.modules.receipt.payment.application.dto.ReceiptPlanView;
import com.codecodify.crm.core.modules.receipt.payment.application.dto.ReceiptStatisticsView;
import com.codecodify.crm.core.modules.receipt.payment.application.dto.ReceiptUpdateCommand;
import com.codecodify.crm.core.modules.receipt.payment.application.dto.ReceiptView;
import com.codecodify.crm.core.modules.receipt.payment.application.port.ReceiptQueryPort;
import com.codecodify.crm.core.modules.receipt.payment.domain.model.Receipt;
import com.codecodify.crm.core.modules.receipt.payment.domain.model.ReceiptAmounts;
import com.codecodify.crm.core.modules.receipt.payment.domain.model.ReceiptPaymentMethod;
import com.codecodify.crm.core.modules.receipt.payment.domain.model.ReceiptPaymentType;
import com.codecodify.crm.core.modules.receipt.payment.domain.model.ReceiptPlan;
import com.codecodify.crm.core.modules.receipt.payment.domain.model.ReceiptPlanStatus;
import com.codecodify.crm.core.modules.receipt.payment.domain.model.ReceiptStatus;
import com.codecodify.crm.core.modules.receipt.payment.domain.repository.ReceiptPlanRepository;
import com.codecodify.crm.core.modules.receipt.payment.domain.repository.ReceiptRepository;
import com.codecodify.crm.core.modules.receipt.support.audit.ReceiptAuditOperatorResolver;
import com.codecodify.crm.core.modules.receipt.support.transaction.ReceiptWriteTransactions;
import com.codecodify.crm.core.modules.system.api.user.UserApi;
import com.codecodify.crm.core.modules.system.api.user.UserDto;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 外贸回款与回款计划（{@code crm_receipt_plan}、{@code crm_receipt}）应用服务：
 * 负责分期回款计划维护（计划总额不超订单总额、一个计划只能对应一笔回款）、
 * 回款单登记、防超收严格校验（先锁订单行再汇总已占用回款）、到账汇率与银行手续费记录、
 * 提交审批、财务/主管审批通过（通过后锁定不可改，并同事务将关联回款计划置为已完成）及审批驳回解绑。
 */
@Service
@RequiredArgsConstructor
public class ReceiptApplicationService {

    private static final String PERM_PLAN_QUERY = "receipt:plan:query";
    private static final String PERM_PLAN_UPDATE = "receipt:plan:update";
    private static final String PERM_PLAN_DELETE = "receipt:plan:delete";

    private static final String PERM_RECEIPT_QUERY = "receipt:receipt:query";
    private static final String PERM_RECEIPT_UPDATE = "receipt:receipt:update";
    private static final String PERM_RECEIPT_DELETE = "receipt:receipt:delete";
    private static final String PERM_RECEIPT_SUBMIT = "receipt:receipt:submit";
    private static final String PERM_RECEIPT_APPROVE = "receipt:receipt:approve";

    /** 供看板使用的排行最大条数。 */
    static final int MAX_RANKING_LIMIT = 100;

    private final ReceiptPlanRepository planRepository;
    private final ReceiptRepository receiptRepository;
    private final ReceiptQueryPort receiptQueries;
    private final ReceiptAccessAuthorizer accessAuthorizer;
    private final CustomerApi customerApi;
    private final UserApi userApi;
    private final ReceiptAuditOperatorResolver operatorResolver;
    private final ReceiptWriteTransactions writeTransactions;
    private final Clock clock;

    // ==================== 1. 分期回款计划（ReceiptPlan） ====================

    /** 新建外贸销售订单分期回款计划（先锁客户行与订单行，校验订单已审批通过且计划总额不超过订单总额）。 */
    public long createReceiptPlan(ReceiptPlanCreateCommand command) {
        Objects.requireNonNull(command, "ReceiptPlanCreateCommand 不能为空");
        ReceiptPaymentType paymentType = ReceiptPaymentType.fromCodeOrDefault(command.paymentType());

        return writeTransactions.required(() -> {
            accessAuthorizer.lockPrivateCustomer(command.customerId());
            OrderDto order = accessAuthorizer.lockAndValidateApprovedOrder(
                    command.customerId(), command.orderId(), command.currency());
            var owner = accessAuthorizer.resolveAndValidateOwner(command.ownerUserId());

            ReceiptPlan plan = ReceiptPlan.create(
                    command.customerId(),
                    command.orderId(),
                    command.periodNo(),
                    paymentType,
                    order.currency(),
                    command.plannedAmount(),
                    command.plannedDate(),
                    command.remindDays(),
                    owner.ownerUserId(),
                    owner.deptId(),
                    command.remark());

            assertPlanTotalWithinOrderLimit(order, plan.plannedAmount(), null);
            return planRepository.createPlan(plan, operatorResolver.resolve(), clock.instant());
        });
    }

    /** 修改尚未绑定回款单且未完成的回款计划。 */
    public boolean updateReceiptPlan(ReceiptPlanUpdateCommand command) {
        Objects.requireNonNull(command, "ReceiptPlanUpdateCommand 不能为空");
        ReceiptPaymentType paymentType = ReceiptPaymentType.fromCodeOrDefault(command.paymentType());

        return writeTransactions.required(() -> {
            var existing = receiptQueries.getReceiptPlan(command.id())
                    .orElseThrow(() -> new BusinessException(ReceiptErrorCodes.RECEIPT_PLAN_NOT_FOUND));
            accessAuthorizer.checkPlanReadable(existing, PERM_PLAN_UPDATE);
            OrderDto order = accessAuthorizer.lockAndValidateApprovedOrder(
                    existing.customerId(), existing.orderId(), existing.currency());

            ReceiptPlan plan = planRepository.lockPlanById(command.id())
                    .orElseThrow(() -> new BusinessException(ReceiptErrorCodes.RECEIPT_PLAN_NOT_FOUND));
            accessAuthorizer.checkPlanWritable(plan, PERM_PLAN_UPDATE);

            plan.update(
                    command.periodNo(),
                    paymentType,
                    command.plannedAmount(),
                    command.plannedDate(),
                    command.remindDays(),
                    command.remark());

            assertPlanTotalWithinOrderLimit(order, plan.plannedAmount(), plan.persistedId());
            if (!plan.changes().isEmpty()) {
                if (!planRepository.updatePlan(plan, operatorResolver.resolve(), clock.instant())) {
                    throw new BusinessException(ReceiptErrorCodes.RECEIPT_PLAN_NOT_FOUND);
                }
            }
            return true;
        });
    }

    /** 逻辑删除尚未绑定回款单且未完成的回款计划。 */
    public void deleteReceiptPlan(long id) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        writeTransactions.required(() -> {
            ReceiptPlan plan = planRepository.lockPlanById(id)
                    .orElseThrow(() -> new BusinessException(ReceiptErrorCodes.RECEIPT_PLAN_NOT_FOUND));
            accessAuthorizer.checkPlanWritable(plan, PERM_PLAN_DELETE);
            plan.assertDeletable();
            Instant now = clock.instant().truncatedTo(ChronoUnit.MILLIS);
            if (!planRepository.deletePlan(id, operatorResolver.resolve(), now)) {
                throw new BusinessException(ReceiptErrorCodes.RECEIPT_PLAN_NOT_FOUND);
            }
        });
    }

    /** 查询单条回款计划详情。 */
    @Transactional(readOnly = true)
    public ReceiptPlanView getReceiptPlan(long id) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        ReceiptPlanView view = receiptQueries.getReceiptPlan(id)
                .orElseThrow(() -> new BusinessException(ReceiptErrorCodes.RECEIPT_PLAN_NOT_FOUND));
        accessAuthorizer.checkPlanReadable(view, PERM_PLAN_QUERY);
        return enrichPlanViews(List.of(view)).getFirst();
    }

    /** 分页查询回款计划列表。 */
    @Transactional(readOnly = true)
    public ReceiptPlanPageView getReceiptPlanPage(ReceiptPlanPageQuery query) {
        ReceiptPlanPageQuery effective = query == null ? ReceiptPlanPageQuery.defaultQuery() : query;
        if (effective.status() != null) {
            ReceiptPlanStatus.fromCode(effective.status());
        }
        ReceiptPlanPageView page = receiptQueries.getReceiptPlanPage(effective);
        if (page.items().isEmpty()) {
            return page;
        }
        return new ReceiptPlanPageView(page.total(), enrichPlanViews(page.items()));
    }

    // ==================== 2. 销售回款单（Receipt） ====================

    /**
     * 登记外贸销售回款单草稿：
     * 按“客户行 → 销售订单行 → 回款计划行（若有）”的固定顺序加排他锁，
     * 校验订单已审批通过、计划尚未绑定其他回款，并严格校验防超收（本次金额 + 已占用回款 <= 订单总金额）。
     */
    public long createReceipt(ReceiptCreateCommand command) {
        Objects.requireNonNull(command, "ReceiptCreateCommand 不能为空");
        ReceiptPaymentType paymentType = ReceiptPaymentType.fromCodeOrDefault(command.paymentType());
        ReceiptPaymentMethod paymentMethod = ReceiptPaymentMethod.fromCodeOrDefault(command.paymentMethod());

        return writeTransactions.required(() -> {
            accessAuthorizer.lockPrivateCustomer(command.customerId());
            OrderDto order = accessAuthorizer.lockAndValidateApprovedOrder(
                    command.customerId(), command.orderId(), command.currency());
            ReceiptPlan boundPlan = lockAndValidatePlanIfPresent(order.id(), command.planId(), null);
            var owner = accessAuthorizer.resolveAndValidateOwner(command.ownerUserId());

            BigDecimal effectiveRate = command.exchangeRate() != null
                    ? command.exchangeRate()
                    : order.exchangeRate();
            ReceiptAmounts amounts = ReceiptAmounts.of(
                    order.currency(),
                    effectiveRate,
                    command.amount(),
                    command.bankFeeAmount());

            assertReceiptWithinOrderRemaining(order, amounts.amount(), null);

            Instant now = clock.instant();
            LocalDate effectiveReceiptDate = command.receiptDate() != null
                    ? command.receiptDate()
                    : LocalDate.ofInstant(now, ZoneOffset.UTC);
            String receiptNo = (command.receiptNo() != null && !command.receiptNo().isBlank())
                    ? Receipt.normalizeReceiptNo(command.receiptNo())
                    : generateDefaultReceiptNo(now);

            Receipt receipt = Receipt.createDraft(
                    receiptNo,
                    command.customerId(),
                    command.orderId(),
                    command.planId(),
                    paymentType,
                    paymentMethod,
                    amounts,
                    effectiveReceiptDate,
                    command.bankReference(),
                    owner.ownerUserId(),
                    owner.deptId(),
                    command.remark());

            if (receiptRepository.existsByReceiptNo(receipt.receiptNo(), null)) {
                throw new BusinessException(ReceiptErrorCodes.RECEIPT_NO_DUPLICATE);
            }
            long operator = operatorResolver.resolve();
            long receiptId;
            try {
                receiptId = receiptRepository.create(receipt, operator, now);
            } catch (DuplicateKeyException _) {
                throw new BusinessException(ReceiptErrorCodes.RECEIPT_NO_DUPLICATE);
            }
            if (boundPlan != null) {
                boundPlan.bindReceipt(receiptId);
                planRepository.updatePlan(boundPlan, operator, now);
            }
            return receiptId;
        });
    }

    /** 修改草稿或已驳回状态的回款单（已审批通过的回款单严禁修改；修改时重新执行防超收校验并同步计划绑定）。 */
    public boolean updateReceipt(ReceiptUpdateCommand command) {
        Objects.requireNonNull(command, "ReceiptUpdateCommand 不能为空");
        ReceiptPaymentType paymentType = ReceiptPaymentType.fromCodeOrDefault(command.paymentType());
        ReceiptPaymentMethod paymentMethod = ReceiptPaymentMethod.fromCodeOrDefault(command.paymentMethod());

        return writeTransactions.required(() -> {
            var existing = receiptQueries.getReceipt(command.id())
                    .orElseThrow(() -> new BusinessException(ReceiptErrorCodes.RECEIPT_NOT_FOUND));
            accessAuthorizer.checkReceiptReadable(existing, PERM_RECEIPT_UPDATE);

            // 按“销售订单行 → 回款计划行 → 回款单自身行”顺序加锁
            OrderDto order = accessAuthorizer.lockAndValidateApprovedOrder(
                    existing.customerId(), existing.orderId(), command.currency());
            Receipt receipt = receiptRepository.lockById(command.id())
                    .orElseThrow(() -> new BusinessException(ReceiptErrorCodes.RECEIPT_NOT_FOUND));
            accessAuthorizer.checkReceiptWritable(receipt, PERM_RECEIPT_UPDATE);
            receipt.status().assertEditable();

            Long previousPlanId = receipt.planId();
            Long nextPlanId = command.planId();
            Instant now = clock.instant();
            long operator = operatorResolver.resolve();

            if (previousPlanId != null && !Objects.equals(previousPlanId, nextPlanId)) {
                planRepository.lockPlanById(previousPlanId).ifPresent(oldPlan -> {
                    if (Objects.equals(oldPlan.receiptId(), receipt.persistedId())) {
                        oldPlan.unbindReceipt();
                        planRepository.updatePlan(oldPlan, operator, now);
                    }
                });
            }
            ReceiptPlan nextPlan = lockAndValidatePlanIfPresent(order.id(), nextPlanId, receipt.persistedId());

            BigDecimal effectiveRate = command.exchangeRate() != null
                    ? command.exchangeRate()
                    : receipt.exchangeRate();
            ReceiptAmounts nextAmounts = ReceiptAmounts.of(
                    order.currency(),
                    effectiveRate,
                    command.amount(),
                    command.bankFeeAmount());

            assertReceiptWithinOrderRemaining(order, nextAmounts.amount(), receipt.persistedId());

            LocalDate effectiveReceiptDate = command.receiptDate() != null
                    ? command.receiptDate()
                    : receipt.receiptDate();
            receipt.updateDraftOrRejected(
                    nextPlanId,
                    paymentType,
                    paymentMethod,
                    nextAmounts,
                    effectiveReceiptDate,
                    command.bankReference(),
                    command.remark());

            if (!receipt.changes().isEmpty()) {
                if (!receiptRepository.update(receipt, operator, now)) {
                    throw new BusinessException(ReceiptErrorCodes.RECEIPT_NOT_FOUND);
                }
            }
            if (nextPlan != null) {
                nextPlan.bindReceipt(receipt.persistedId());
                if (!nextPlan.changes().isEmpty()) {
                    planRepository.updatePlan(nextPlan, operator, now);
                }
            }
            return true;
        });
    }

    /** 提交回款单进入审批中状态（提交时再次加锁订单行校验防超收与回款计划绑定）。 */
    public ReceiptStatus submitReceipt(long id) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        return writeTransactions.required(() -> {
            var existing = receiptQueries.getReceipt(id)
                    .orElseThrow(() -> new BusinessException(ReceiptErrorCodes.RECEIPT_NOT_FOUND));
            accessAuthorizer.checkReceiptReadable(existing, PERM_RECEIPT_SUBMIT);

            OrderDto order = accessAuthorizer.lockAndValidateApprovedOrder(
                    existing.customerId(), existing.orderId(), existing.currency());
            Receipt receipt = receiptRepository.lockById(id)
                    .orElseThrow(() -> new BusinessException(ReceiptErrorCodes.RECEIPT_NOT_FOUND));
            accessAuthorizer.checkReceiptWritable(receipt, PERM_RECEIPT_SUBMIT);
            assertReceiptWithinOrderRemaining(order, receipt.amount(), receipt.persistedId());

            Instant now = clock.instant();
            long operator = operatorResolver.resolve();
            if (receipt.planId() != null) {
                ReceiptPlan plan = lockAndValidatePlanIfPresent(order.id(), receipt.planId(), receipt.persistedId());
                if (plan != null) {
                    plan.bindReceipt(receipt.persistedId());
                    if (!plan.changes().isEmpty()) {
                        planRepository.updatePlan(plan, operator, now);
                    }
                }
            }
            receipt.submit();
            if (!receiptRepository.update(receipt, operator, now)) {
                throw new BusinessException(ReceiptErrorCodes.RECEIPT_NOT_FOUND);
            }
            return receipt.status();
        });
    }

    /**
     * 财务、主管或老板审批通过回款单：
     * 加锁订单行再次校验防超收，将回款单置为 {@code APPROVED(2)}（锁定后不可修改），
     * 并同事务将关联回款计划（若有）置为 {@code COMPLETED(1)}。
     */
    public void approveReceipt(long id) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        long approverId = accessAuthorizer.currentOperatorUserId();
        writeTransactions.required(() -> {
            var existing = receiptQueries.getReceipt(id)
                    .orElseThrow(() -> new BusinessException(ReceiptErrorCodes.RECEIPT_NOT_FOUND));
            accessAuthorizer.checkReceiptReadable(existing, PERM_RECEIPT_APPROVE);

            OrderDto order = accessAuthorizer.lockAndValidateApprovedOrder(
                    existing.customerId(), existing.orderId(), existing.currency());
            Receipt receipt = receiptRepository.lockById(id)
                    .orElseThrow(() -> new BusinessException(ReceiptErrorCodes.RECEIPT_NOT_FOUND));
            accessAuthorizer.checkReceiptWritable(receipt, PERM_RECEIPT_APPROVE);
            assertReceiptWithinOrderRemaining(order, receipt.amount(), receipt.persistedId());

            Instant now = clock.instant();
            long operator = operatorResolver.resolve();
            receipt.approve(approverId, now);
            if (!receiptRepository.update(receipt, operator, now)) {
                throw new BusinessException(ReceiptErrorCodes.RECEIPT_NOT_FOUND);
            }
            if (receipt.planId() != null) {
                ReceiptPlan plan = lockAndValidatePlanIfPresent(order.id(), receipt.planId(), receipt.persistedId());
                if (plan != null) {
                    plan.markCompleted(receipt.persistedId());
                    planRepository.updatePlan(plan, operator, now);
                }
            }
        });
    }

    /** 审批驳回回款单（必填驳回原因，并同事务解绑关联回款计划以便重新登记）。 */
    public void rejectReceipt(long id, String rejectReason) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        long approverId = accessAuthorizer.currentOperatorUserId();
        writeTransactions.required(() -> {
            Receipt receipt = receiptRepository.lockById(id)
                    .orElseThrow(() -> new BusinessException(ReceiptErrorCodes.RECEIPT_NOT_FOUND));
            accessAuthorizer.checkReceiptWritable(receipt, PERM_RECEIPT_APPROVE);
            Instant now = clock.instant();
            long operator = operatorResolver.resolve();
            receipt.reject(approverId, rejectReason, now);
            if (!receiptRepository.update(receipt, operator, now)) {
                throw new BusinessException(ReceiptErrorCodes.RECEIPT_NOT_FOUND);
            }
            if (receipt.planId() != null) {
                planRepository.lockPlanById(receipt.planId()).ifPresent(plan -> {
                    if (Objects.equals(plan.receiptId(), receipt.persistedId())) {
                        plan.unbindReceipt();
                        planRepository.updatePlan(plan, operator, now);
                    }
                });
            }
        });
    }

    /** 将审批中状态的回款单撤回至草稿（已审批通过的回款单严禁撤回）。 */
    public void withdrawReceipt(long id) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        writeTransactions.required(() -> {
            Receipt receipt = receiptRepository.lockById(id)
                    .orElseThrow(() -> new BusinessException(ReceiptErrorCodes.RECEIPT_NOT_FOUND));
            accessAuthorizer.checkReceiptWritable(receipt, PERM_RECEIPT_SUBMIT);
            receipt.withdrawToDraft();
            if (!receiptRepository.update(receipt, operatorResolver.resolve(), clock.instant())) {
                throw new BusinessException(ReceiptErrorCodes.RECEIPT_NOT_FOUND);
            }
        });
    }

    /** 逻辑删除草稿或已驳回状态的回款单（已审批通过的回款单严禁删除；删除时自动解绑关联回款计划）。 */
    public void deleteReceipt(long id) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        writeTransactions.required(() -> {
            Receipt receipt = receiptRepository.lockById(id)
                    .orElseThrow(() -> new BusinessException(ReceiptErrorCodes.RECEIPT_NOT_FOUND));
            accessAuthorizer.checkReceiptWritable(receipt, PERM_RECEIPT_DELETE);
            receipt.status().assertDeletable();

            Instant now = clock.instant().truncatedTo(ChronoUnit.MILLIS);
            long operator = operatorResolver.resolve();
            if (receipt.planId() != null) {
                planRepository.lockPlanById(receipt.planId()).ifPresent(plan -> {
                    if (Objects.equals(plan.receiptId(), receipt.persistedId())) {
                        plan.unbindReceipt();
                        planRepository.updatePlan(plan, operator, now);
                    }
                });
            }
            if (!receiptRepository.delete(id, operator, now)) {
                throw new BusinessException(ReceiptErrorCodes.RECEIPT_NOT_FOUND);
            }
        });
    }

    /** 查询单条回款单详情。 */
    @Transactional(readOnly = true)
    public ReceiptView getReceipt(long id) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        ReceiptView view = receiptQueries.getReceipt(id)
                .orElseThrow(() -> new BusinessException(ReceiptErrorCodes.RECEIPT_NOT_FOUND));
        accessAuthorizer.checkReceiptReadable(view, PERM_RECEIPT_QUERY);
        return enrichReceiptViews(List.of(view)).getFirst();
    }

    /** 分页查询回款单列表。 */
    @Transactional(readOnly = true)
    public ReceiptPageView getReceiptPage(ReceiptPageQuery query) {
        ReceiptPageQuery effective = query == null ? ReceiptPageQuery.defaultQuery() : query;
        if (effective.status() != null) {
            ReceiptStatus.fromCode(effective.status());
        }
        ReceiptPageView page = receiptQueries.getReceiptPage(effective);
        if (page.items().isEmpty()) {
            return page;
        }
        return new ReceiptPageView(page.total(), enrichReceiptViews(page.items()));
    }

    // ==================== 3. 供跨模块 ReceiptApi 调用的方法 ====================

    @Transactional(readOnly = true)
    public Optional<ReceiptView> getReceiptRaw(long id) {
        if (id <= 0L) {
            return Optional.empty();
        }
        return receiptQueries.getReceipt(id);
    }

    @Transactional(readOnly = true)
    public Optional<ReceiptPlanView> getReceiptPlanRaw(long id) {
        if (id <= 0L) {
            return Optional.empty();
        }
        return receiptQueries.getReceiptPlan(id);
    }

    @Transactional(readOnly = true)
    public List<ReceiptView> listReceiptsByOrderIdRaw(long orderId) {
        if (orderId <= 0L) {
            return List.of();
        }
        return List.copyOf(receiptQueries.listReceiptsByOrderId(orderId));
    }

    @Transactional(readOnly = true)
    public List<ReceiptPlanView> listPlansByOrderIdRaw(long orderId) {
        if (orderId <= 0L) {
            return List.of();
        }
        return List.copyOf(receiptQueries.listPlansByOrderId(orderId));
    }

    @Transactional(readOnly = true)
    public BigDecimal sumApprovedReceiptAmountByOrderIdRaw(long orderId) {
        if (orderId <= 0L) {
            return ReceiptAmounts.ZERO_AMOUNT;
        }
        return receiptQueries.sumApprovedReceiptAmountByOrderId(orderId);
    }

    /** 供跨模块 ReceiptApi 汇总期内审批通过回款、期末累计已回款与负责人排行（供看板统计，受当前用户数据范围约束）。 */
    @Transactional(readOnly = true)
    public ReceiptStatisticsView getStatisticsRaw(Instant startTime, Instant endTime, int rankingLimit) {
        if (startTime == null || endTime == null || !startTime.isBefore(endTime)) {
            throw new InvalidParameterException("统计时间区间无效：startTime 必须早于 endTime");
        }
        if (rankingLimit <= 0 || rankingLimit > MAX_RANKING_LIMIT) {
            throw new InvalidParameterException("排行条数必须在 1 到 " + MAX_RANKING_LIMIT + " 之间");
        }
        return receiptQueries.getStatistics(startTime, endTime, rankingLimit);
    }

    // ==================== 4. 内部防超收与计划校验助手 ====================

    private void assertPlanTotalWithinOrderLimit(OrderDto lockedOrder, BigDecimal currentPlanAmount, Long excludePlanId) {
        BigDecimal otherPlansSum = planRepository.sumActivePlannedAmountByOrderForUpdate(
                lockedOrder.id(), excludePlanId);
        if (otherPlansSum.add(currentPlanAmount).compareTo(lockedOrder.totalAmount()) > 0) {
            throw new BusinessException(ReceiptErrorCodes.RECEIPT_PLAN_AMOUNT_EXCEEDS_ORDER);
        }
    }

    private void assertReceiptWithinOrderRemaining(
            OrderDto lockedOrder,
            BigDecimal currentReceiptAmount,
            Long excludeReceiptId) {
        BigDecimal occupiedSum = receiptRepository.sumOccupiedReceiptAmountByOrderForUpdate(
                lockedOrder.id(), excludeReceiptId);
        if (occupiedSum.add(currentReceiptAmount).compareTo(lockedOrder.totalAmount()) > 0) {
            throw new BusinessException(ReceiptErrorCodes.RECEIPT_AMOUNT_EXCEEDS_ORDER_REMAINING);
        }
    }

    private ReceiptPlan lockAndValidatePlanIfPresent(long orderId, Long planId, Long currentReceiptId) {
        if (planId == null) {
            return null;
        }
        ReceiptPlan plan = planRepository.lockPlanById(planId)
                .orElseThrow(() -> new BusinessException(ReceiptErrorCodes.RECEIPT_PLAN_NOT_FOUND));
        if (plan.orderId() != orderId) {
            throw new BusinessException(ReceiptErrorCodes.RECEIPT_PLAN_ORDER_MISMATCH);
        }
        plan.status().assertBindableTo(plan.receiptId(), currentReceiptId);
        return plan;
    }

    private static String generateDefaultReceiptNo(Instant now) {
        return "RC-" + now.toEpochMilli();
    }

    private List<ReceiptPlanView> enrichPlanViews(List<ReceiptPlanView> views) {
        Set<Long> customerIds = new HashSet<>();
        Set<Long> userIds = new HashSet<>();
        for (ReceiptPlanView v : views) {
            customerIds.add(v.customerId());
            if (v.ownerUserId() > 0L) {
                userIds.add(v.ownerUserId());
            }
        }
        Map<Long, String> customerNames = resolveCustomerNames(customerIds);
        Map<Long, String> userNames = resolveUserNames(userIds);
        return views.stream()
                .map(v -> v.withEnrichment(
                        customerNames.get(v.customerId()),
                        userNames.get(v.ownerUserId())))
                .toList();
    }

    private List<ReceiptView> enrichReceiptViews(List<ReceiptView> views) {
        Set<Long> customerIds = new HashSet<>();
        Set<Long> userIds = new HashSet<>();
        for (ReceiptView v : views) {
            customerIds.add(v.customerId());
            if (v.ownerUserId() > 0L) {
                userIds.add(v.ownerUserId());
            }
        }
        Map<Long, String> customerNames = resolveCustomerNames(customerIds);
        Map<Long, String> userNames = resolveUserNames(userIds);
        return views.stream()
                .map(v -> v.withEnrichment(
                        customerNames.get(v.customerId()),
                        userNames.get(v.ownerUserId())))
                .toList();
    }

    private Map<Long, String> resolveCustomerNames(Set<Long> customerIds) {
        return customerIds.isEmpty()
                ? Map.of()
                : customerApi.getCustomers(customerIds).stream()
                .collect(Collectors.toMap(CustomerDto::id, CustomerDto::name));
    }

    private Map<Long, String> resolveUserNames(Set<Long> userIds) {
        return userIds.isEmpty()
                ? Map.of()
                : userApi.getUsers(userIds).stream()
                .collect(Collectors.toMap(
                        UserDto::id,
                        u -> u.nickname() != null && !u.nickname().isBlank() ? u.nickname() : u.username()));
    }
}

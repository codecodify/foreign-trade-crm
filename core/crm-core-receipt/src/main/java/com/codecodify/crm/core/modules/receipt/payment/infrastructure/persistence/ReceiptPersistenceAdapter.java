package com.codecodify.crm.core.modules.receipt.payment.infrastructure.persistence;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.codecodify.crm.core.modules.receipt.payment.application.dto.ReceiptPageQuery;
import com.codecodify.crm.core.modules.receipt.payment.application.dto.ReceiptPageView;
import com.codecodify.crm.core.modules.receipt.payment.application.dto.ReceiptPlanPageQuery;
import com.codecodify.crm.core.modules.receipt.payment.application.dto.ReceiptPlanPageView;
import com.codecodify.crm.core.modules.receipt.payment.application.dto.ReceiptPlanView;
import com.codecodify.crm.core.modules.receipt.payment.application.dto.ReceiptStatisticsView;
import com.codecodify.crm.core.modules.receipt.payment.application.dto.ReceiptView;
import com.codecodify.crm.core.modules.receipt.payment.application.port.ReceiptQueryPort;
import com.codecodify.crm.core.modules.receipt.payment.domain.model.Receipt;
import com.codecodify.crm.core.modules.receipt.payment.domain.model.ReceiptAmounts;
import com.codecodify.crm.core.modules.receipt.payment.domain.model.ReceiptPlan;
import com.codecodify.crm.core.modules.receipt.payment.domain.repository.ReceiptPlanRepository;
import com.codecodify.crm.core.modules.receipt.payment.domain.repository.ReceiptRepository;
import com.codecodify.crm.core.modules.receipt.support.persistence.ReceiptSqlLikes;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * 外贸回款计划与回款单仓储及只读查询端口的 MyBatis-Plus 持久化适配器实现。
 */
@Repository
@RequiredArgsConstructor
public class ReceiptPersistenceAdapter implements ReceiptPlanRepository, ReceiptRepository, ReceiptQueryPort {

    private final ReceiptPlanMapper planMapper;
    private final ReceiptMapper receiptMapper;

    // ==================== 1. ReceiptPlanRepository ====================

    @Override
    public Optional<ReceiptPlan> lockPlanById(long id) {
        return Optional.ofNullable(planMapper.selectByIdForUpdate(id))
                .map(ReceiptPlanPO::toDomain);
    }

    @Override
    public long createPlan(ReceiptPlan plan, long operator, Instant now) {
        ReceiptPlanPO po = ReceiptPlanPO.fromNew(plan, operator, now);
        planMapper.insert(po);
        return po.getId();
    }

    @Override
    public boolean updatePlan(ReceiptPlan plan, long operator, Instant now) {
        if (plan.changes().isEmpty()) {
            return true;
        }
        LambdaUpdateWrapper<ReceiptPlanPO> update = Wrappers.<ReceiptPlanPO>lambdaUpdate()
                .eq(ReceiptPlanPO::getId, plan.persistedId());
        for (var change : plan.changes()) {
            switch (change) {
                case PERIOD_NO -> update.set(ReceiptPlanPO::getPeriodNo, plan.periodNo());
                case PAYMENT_TYPE -> update.set(ReceiptPlanPO::getPaymentType, plan.paymentType().name());
                case PLANNED_AMOUNT -> update.set(ReceiptPlanPO::getPlannedAmount, plan.plannedAmount());
                case PLANNED_DATE -> update.set(ReceiptPlanPO::getPlannedDate, plan.plannedDate());
                case REMIND_DAYS -> update.set(ReceiptPlanPO::getRemindDays, plan.remindDays());
                case RECEIPT_ID -> update.set(ReceiptPlanPO::getReceiptId, plan.receiptId());
                case STATUS -> update.set(ReceiptPlanPO::getStatus, plan.status().code());
                case REMARK -> update.set(ReceiptPlanPO::getRemark, plan.remark());
            }
        }
        update.set(ReceiptPlanPO::getUpdater, operator)
                .set(ReceiptPlanPO::getUpdateTime, now);
        return planMapper.update(null, update) > 0;
    }

    @Override
    public BigDecimal sumActivePlannedAmountByOrderForUpdate(long orderId, Long excludePlanId) {
        BigDecimal sum = planMapper.sumActivePlannedAmountByOrderForUpdate(orderId, excludePlanId);
        return sum == null ? ReceiptAmounts.ZERO_AMOUNT : sum.setScale(4, RoundingMode.HALF_UP);
    }

    @Override
    public int transferPendingPlansByCustomer(
            long customerId,
            Long fromUserId,
            long toUserId,
            Long toDeptId,
            long operator,
            Instant now) {
        return planMapper.transferPendingByCustomer(
                customerId, fromUserId, toUserId, toDeptId, operator, now);
    }

    @Override
    public int rebindCustomerPlans(
            long sourceCustomerId,
            long targetCustomerId,
            Long targetOwnerUserId,
            Long targetDeptId,
            long operator,
            Instant now) {
        return planMapper.rebindCustomerPlans(
                sourceCustomerId, targetCustomerId, targetOwnerUserId, targetDeptId, operator, now);
    }

    @Override
    public boolean deletePlan(long id, long operator, Instant now) {
        return planMapper.logicalDeleteWithAudit(id, operator, now, now.toEpochMilli()) > 0;
    }

    // ==================== 2. ReceiptRepository ====================

    @Override
    public Optional<Receipt> lockById(long id) {
        return Optional.ofNullable(receiptMapper.selectByIdForUpdate(id))
                .map(ReceiptPO::toDomain);
    }

    @Override
    public long create(Receipt receipt, long operator, Instant now) {
        ReceiptPO po = ReceiptPO.fromNew(receipt, operator, now);
        receiptMapper.insert(po);
        return po.getId();
    }

    @Override
    public boolean update(Receipt receipt, long operator, Instant now) {
        if (receipt.changes().isEmpty()) {
            return true;
        }
        LambdaUpdateWrapper<ReceiptPO> update = Wrappers.<ReceiptPO>lambdaUpdate()
                .eq(ReceiptPO::getId, receipt.persistedId());
        for (var change : receipt.changes()) {
            switch (change) {
                case PLAN_ID -> update.set(ReceiptPO::getPlanId, receipt.planId());
                case PAYMENT_TYPE -> update.set(ReceiptPO::getPaymentType, receipt.paymentType().name());
                case PAYMENT_METHOD -> update.set(ReceiptPO::getPaymentMethod, receipt.paymentMethod().name());
                case AMOUNTS -> update
                        .set(ReceiptPO::getCurrency, receipt.currency())
                        .set(ReceiptPO::getExchangeRate, receipt.exchangeRate())
                        .set(ReceiptPO::getAmount, receipt.amount())
                        .set(ReceiptPO::getBankFeeAmount, receipt.bankFeeAmount())
                        .set(ReceiptPO::getNetReceivedAmount, receipt.netReceivedAmount());
                case RECEIPT_DATE -> update.set(ReceiptPO::getReceiptDate, receipt.receiptDate());
                case BANK_REFERENCE -> update.set(ReceiptPO::getBankReference, receipt.bankReference());
                case STATUS -> update.set(ReceiptPO::getStatus, receipt.status().code());
                case REJECT_REASON -> update.set(ReceiptPO::getRejectReason, receipt.rejectReason());
                case APPROVER -> update
                        .set(ReceiptPO::getApproverUserId, receipt.approverUserId())
                        .set(ReceiptPO::getApproveTime, receipt.approveTime());
                case REMARK -> update.set(ReceiptPO::getRemark, receipt.remark());
            }
        }
        update.set(ReceiptPO::getUpdater, operator)
                .set(ReceiptPO::getUpdateTime, now);
        return receiptMapper.update(null, update) > 0;
    }

    @Override
    public boolean existsByReceiptNo(String normalizedReceiptNo, Long excludeId) {
        LambdaQueryWrapper<ReceiptPO> query = Wrappers.<ReceiptPO>lambdaQuery()
                .eq(ReceiptPO::getReceiptNo, normalizedReceiptNo);
        if (excludeId != null) {
            query.ne(ReceiptPO::getId, excludeId);
        }
        return receiptMapper.selectCount(query) > 0;
    }

    @Override
    public BigDecimal sumOccupiedReceiptAmountByOrderForUpdate(long orderId, Long excludeReceiptId) {
        BigDecimal sum = receiptMapper.sumOccupiedAmountByOrderForUpdate(orderId, excludeReceiptId);
        return sum == null ? ReceiptAmounts.ZERO_AMOUNT : sum.setScale(4, RoundingMode.HALF_UP);
    }

    @Override
    public int transferUnapprovedReceiptsByCustomer(
            long customerId,
            Long fromUserId,
            long toUserId,
            Long toDeptId,
            long operator,
            Instant now) {
        return receiptMapper.transferUnapprovedByCustomer(
                customerId, fromUserId, toUserId, toDeptId, operator, now);
    }

    @Override
    public int rebindCustomerReceipts(
            long sourceCustomerId,
            long targetCustomerId,
            Long targetOwnerUserId,
            Long targetDeptId,
            long operator,
            Instant now) {
        return receiptMapper.rebindCustomerReceipts(
                sourceCustomerId, targetCustomerId, targetOwnerUserId, targetDeptId, operator, now);
    }

    @Override
    public boolean delete(long id, long operator, Instant now) {
        return receiptMapper.logicalDeleteWithAudit(id, operator, now, now.toEpochMilli()) > 0;
    }

    // ==================== 3. ReceiptQueryPort ====================

    @Override
    public Optional<ReceiptView> getReceipt(long id) {
        return Optional.ofNullable(receiptMapper.selectRawById(id)).map(ReceiptPO::toView);
    }

    @Override
    public ReceiptPageView getReceiptPage(ReceiptPageQuery request) {
        ReceiptPageQuery query = request == null ? ReceiptPageQuery.defaultQuery() : request;
        LambdaQueryWrapper<ReceiptPO> condition = Wrappers.<ReceiptPO>lambdaQuery();
        if (query.customerId() != null) {
            condition.eq(ReceiptPO::getCustomerId, query.customerId());
        }
        if (query.orderId() != null) {
            condition.eq(ReceiptPO::getOrderId, query.orderId());
        }
        if (query.planId() != null) {
            condition.eq(ReceiptPO::getPlanId, query.planId());
        }
        if (query.status() != null) {
            condition.eq(ReceiptPO::getStatus, query.status());
        }
        if (query.ownerUserId() != null) {
            condition.eq(ReceiptPO::getOwnerUserId, query.ownerUserId());
        }
        String pattern = ReceiptSqlLikes.containsPattern(query.keyword());
        if (pattern != null) {
            condition.apply("(receipt_no LIKE {0} ESCAPE '\\\\' OR bank_reference LIKE {0} ESCAPE '\\\\')",
                    pattern, pattern);
        }
        condition.orderByDesc(ReceiptPO::getId);

        long total = receiptMapper.selectCount(condition);
        if (total == 0L) {
            return new ReceiptPageView(0L, List.of());
        }
        Page<ReceiptPO> page = receiptMapper.selectPage(
                Page.of(query.pageNo(), query.pageSize(), false),
                condition);
        return new ReceiptPageView(
                total,
                page.getRecords().stream().map(ReceiptPO::toView).toList());
    }

    @Override
    public List<ReceiptView> listReceiptsByOrderId(long orderId) {
        return receiptMapper.selectByOrderId(orderId).stream()
                .map(ReceiptPO::toView)
                .toList();
    }

    @Override
    public BigDecimal sumApprovedReceiptAmountByOrderId(long orderId) {
        BigDecimal sum = receiptMapper.sumApprovedAmountByOrderId(orderId);
        return sum == null ? ReceiptAmounts.ZERO_AMOUNT : sum.setScale(4, RoundingMode.HALF_UP);
    }

    @Override
    public Optional<ReceiptPlanView> getReceiptPlan(long id) {
        return Optional.ofNullable(planMapper.selectRawById(id)).map(ReceiptPlanPO::toView);
    }

    @Override
    public ReceiptPlanPageView getReceiptPlanPage(ReceiptPlanPageQuery request) {
        ReceiptPlanPageQuery query = request == null ? ReceiptPlanPageQuery.defaultQuery() : request;
        LambdaQueryWrapper<ReceiptPlanPO> condition = Wrappers.<ReceiptPlanPO>lambdaQuery();
        if (query.customerId() != null) {
            condition.eq(ReceiptPlanPO::getCustomerId, query.customerId());
        }
        if (query.orderId() != null) {
            condition.eq(ReceiptPlanPO::getOrderId, query.orderId());
        }
        if (query.status() != null) {
            condition.eq(ReceiptPlanPO::getStatus, query.status());
        }
        if (query.ownerUserId() != null) {
            condition.eq(ReceiptPlanPO::getOwnerUserId, query.ownerUserId());
        }
        condition.orderByAsc(ReceiptPlanPO::getPlannedDate)
                .orderByAsc(ReceiptPlanPO::getPeriodNo)
                .orderByDesc(ReceiptPlanPO::getId);

        long total = planMapper.selectCount(condition);
        if (total == 0L) {
            return new ReceiptPlanPageView(0L, List.of());
        }
        Page<ReceiptPlanPO> page = planMapper.selectPage(
                Page.of(query.pageNo(), query.pageSize(), false),
                condition);
        return new ReceiptPlanPageView(
                total,
                page.getRecords().stream().map(ReceiptPlanPO::toView).toList());
    }

    @Override
    public List<ReceiptPlanView> listPlansByOrderId(long orderId) {
        return planMapper.selectByOrderId(orderId).stream()
                .map(ReceiptPlanPO::toView)
                .toList();
    }

    @Override
    public long countDueReceiptPlans(long ownerUserId, LocalDate warningThresholdDate) {
        return planMapper.countDueByOwner(ownerUserId, warningThresholdDate);
    }

    @Override
    public ReceiptPlanPageView getDueReceiptPlanPage(
            long ownerUserId,
            LocalDate warningThresholdDate,
            int pageNo,
            int pageSize) {
        long total = planMapper.countDueByOwner(ownerUserId, warningThresholdDate);
        if (total == 0L) {
            return new ReceiptPlanPageView(0L, List.of());
        }
        int offset = Math.max(0, (pageNo - 1) * pageSize);
        List<ReceiptPlanView> items = planMapper.selectDueByOwner(
                        ownerUserId, warningThresholdDate, offset, pageSize).stream()
                .map(ReceiptPlanPO::toView)
                .toList();
        return new ReceiptPlanPageView(total, items);
    }

    @Override
    public boolean existsActiveByCustomerIdForUpdate(long customerId) {
        return planMapper.selectActiveIdByCustomerIdForUpdate(customerId) != null
                || receiptMapper.selectActiveIdByCustomerIdForUpdate(customerId) != null;
    }

    @Override
    public boolean existsActiveByOrderIdForUpdate(long orderId) {
        return planMapper.selectActiveIdByOrderIdForUpdate(orderId) != null
                || receiptMapper.selectActiveIdByOrderIdForUpdate(orderId) != null;
    }

    @Override
    public ReceiptStatisticsView getStatistics(Instant startTime, Instant endTime, int rankingLimit) {
        return new ReceiptStatisticsView(
                toCurrencyAmounts(receiptMapper.selectApprovedAmountRows(startTime, endTime)),
                toCurrencyAmounts(receiptMapper.selectReceivedAmountRows(endTime)),
                receiptMapper.selectOwnerRankingRows(startTime, endTime, rankingLimit).stream()
                        .map(row -> new ReceiptStatisticsView.OwnerAmount(
                                row.ownerUserId(), row.itemCount(), row.mainCurrencyAmount()))
                        .toList());
    }

    private static List<ReceiptStatisticsView.CurrencyAmount> toCurrencyAmounts(List<ReceiptMapper.CurrencyAmountRow> rows) {
        return rows.stream()
                .map(row -> new ReceiptStatisticsView.CurrencyAmount(
                        row.currency(), row.itemCount(), row.amount(), row.mainCurrencyAmount()))
                .toList();
    }
}

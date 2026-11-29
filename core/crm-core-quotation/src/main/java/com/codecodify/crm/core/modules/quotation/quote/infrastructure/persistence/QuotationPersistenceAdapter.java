package com.codecodify.crm.core.modules.quotation.quote.infrastructure.persistence;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.codecodify.crm.core.modules.quotation.quote.application.dto.QuotationItemView;
import com.codecodify.crm.core.modules.quotation.quote.application.dto.QuotationPageQuery;
import com.codecodify.crm.core.modules.quotation.quote.application.dto.QuotationPageView;
import com.codecodify.crm.core.modules.quotation.quote.application.dto.QuotationView;
import com.codecodify.crm.core.modules.quotation.quote.application.port.QuotationQueryPort;
import com.codecodify.crm.core.modules.quotation.quote.domain.model.Quotation;
import com.codecodify.crm.core.modules.quotation.quote.domain.model.QuotationItem;
import com.codecodify.crm.core.modules.quotation.quote.domain.model.QuotationItems;
import com.codecodify.crm.core.modules.quotation.quote.domain.repository.QuotationRepository;
import com.codecodify.crm.core.modules.quotation.support.persistence.QuotationSqlLikes;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * 外贸报价单与产品明细仓储及查询端口的 MyBatis-Plus 持久化实现。
 */
@Repository
@RequiredArgsConstructor
public class QuotationPersistenceAdapter implements QuotationRepository, QuotationQueryPort {

    private final QuotationMapper quotationMapper;
    private final QuotationItemMapper itemMapper;

    @Override
    public Optional<Quotation> lockById(long id) {
        return Optional.ofNullable(quotationMapper.selectByIdForUpdate(id)).map(QuotationPO::toDomain);
    }

    @Override
    public long create(Quotation quotation, long operator, Instant now) {
        if (quotation.id() != null) {
            throw new IllegalArgumentException("新建报价单不能已有 ID");
        }
        QuotationPO row = QuotationPO.fromNew(quotation, operator, now);
        if (quotationMapper.insert(row) != 1 || row.getId() == null) {
            throw new IllegalStateException("报价单插入未返回有效 ID");
        }
        return row.getId();
    }

    @Override
    public boolean update(Quotation quotation, long operator, Instant now) {
        var update = Wrappers.<QuotationPO>lambdaUpdate().eq(QuotationPO::getId, quotation.persistedId());
        for (var change : quotation.changes()) {
            switch (change) {
                case RELATIONS -> {
                    update.set(QuotationPO::getOpportunityId, quotation.opportunityId());
                    update.set(QuotationPO::getContactId, quotation.contactId());
                }
                case TERMS_AND_PRICING -> {
                    update.set(QuotationPO::getCurrency, quotation.currency());
                    update.set(QuotationPO::getExchangeRate, quotation.exchangeRate());
                    update.set(QuotationPO::getIncoterm, quotation.incoterm().name());
                    update.set(QuotationPO::getValidUntil, quotation.validUntil());
                    update.set(QuotationPO::getDiscountPercent, quotation.discountPercent());
                    update.set(QuotationPO::getFreightAmount, quotation.freightAmount());
                    update.set(QuotationPO::getInsuranceAmount, quotation.insuranceAmount());
                    update.set(QuotationPO::getItemsTotalAmount, quotation.itemsTotalAmount());
                    update.set(QuotationPO::getTotalAmount, quotation.totalAmount());
                    update.set(QuotationPO::getApprovalRequired, quotation.approvalRequired() ? 1 : 0);
                }
                case STATUS_AND_AUDIT -> {
                    update.set(QuotationPO::getStatus, quotation.status().code());
                    update.set(QuotationPO::getRejectReason, quotation.rejectReason());
                    update.set(QuotationPO::getApproverUserId, quotation.approverUserId());
                    update.set(QuotationPO::getApproveTime, quotation.approveTime());
                    update.set(QuotationPO::getSentTime, quotation.sentTime());
                    update.set(QuotationPO::getConfirmTime, quotation.confirmTime());
                }
                case PI_CONVERSION -> {
                    update.set(QuotationPO::getPiNo, quotation.piNo());
                    update.set(QuotationPO::getPiTime, quotation.piTime());
                }
                case REMARK -> update.set(QuotationPO::getRemark, quotation.remark());
            }
        }
        update.set(QuotationPO::getUpdater, operator).set(QuotationPO::getUpdateTime, now);
        return quotationMapper.update(null, update) > 0;
    }

    @Override
    public void replaceItems(long quotationId, QuotationItems items, long operator, Instant now) {
        itemMapper.logicalDeleteByQuotationId(quotationId, operator, now, now.toEpochMilli());
        if (items == null) {
            return;
        }
        for (QuotationItem item : items.asList()) {
            itemMapper.insert(QuotationItemPO.fromNew(quotationId, item, operator, now));
        }
    }

    @Override
    public boolean existsByQuoteNo(String quoteNo, Long excludeId) {
        var query = Wrappers.<QuotationPO>lambdaQuery().eq(QuotationPO::getQuoteNo, quoteNo);
        if (excludeId != null) {
            query.ne(QuotationPO::getId, excludeId);
        }
        return quotationMapper.selectCount(query) > 0;
    }

    @Override
    public int transferQuotationsByCustomer(
            long customerId,
            Long fromUserId,
            long toUserId,
            Long toDeptId,
            long operator,
            Instant now) {
        return quotationMapper.transferByCustomer(
                customerId, fromUserId, toUserId, toDeptId, operator, now);
    }

    @Override
    public int rebindCustomerQuotations(
            long sourceCustomerId,
            long targetCustomerId,
            Long targetOwnerUserId,
            Long targetDeptId,
            long operator,
            Instant now) {
        return quotationMapper.rebindCustomerQuotations(
                sourceCustomerId, targetCustomerId, targetOwnerUserId, targetDeptId, operator, now);
    }

    @Override
    public boolean delete(long id, long operator, Instant now) {
        long deletedMillis = now.toEpochMilli();
        itemMapper.logicalDeleteByQuotationId(id, operator, now, deletedMillis);
        return quotationMapper.logicalDeleteWithAudit(id, operator, now, deletedMillis) > 0;
    }

    @Override
    public Optional<QuotationView> getQuotation(long id) {
        return Optional.ofNullable(quotationMapper.selectRawById(id)).map(QuotationPO::toView);
    }

    @Override
    public Optional<QuotationView> lockQuotation(long id) {
        return Optional.ofNullable(quotationMapper.selectByIdForUpdate(id)).map(QuotationPO::toView);
    }

    @Override
    public QuotationPageView getQuotationPage(QuotationPageQuery request) {
        QuotationPageQuery query = request == null ? QuotationPageQuery.defaultQuery() : request;
        LambdaQueryWrapper<QuotationPO> condition = Wrappers.<QuotationPO>lambdaQuery();
        if (query.customerId() != null) {
            condition.eq(QuotationPO::getCustomerId, query.customerId());
        }
        if (query.opportunityId() != null) {
            condition.eq(QuotationPO::getOpportunityId, query.opportunityId());
        }
        if (query.status() != null) {
            condition.eq(QuotationPO::getStatus, query.status());
        }
        if (query.ownerUserId() != null) {
            condition.eq(QuotationPO::getOwnerUserId, query.ownerUserId());
        }
        String pattern = QuotationSqlLikes.containsPattern(query.keyword());
        if (pattern != null) {
            condition.apply("(quote_no LIKE {0} ESCAPE '\\\\' OR pi_no LIKE {0} ESCAPE '\\\\')",
                    pattern, pattern);
        }
        condition.orderByDesc(QuotationPO::getId);

        long total = quotationMapper.selectCount(condition);
        if (total == 0L) {
            return new QuotationPageView(0L, List.of());
        }
        Page<QuotationPO> page = quotationMapper.selectPage(
                Page.of(query.pageNo(), query.pageSize(), false),
                condition);
        return new QuotationPageView(
                total,
                page.getRecords().stream().map(QuotationPO::toView).toList());
    }

    @Override
    public List<QuotationItemView> listItemsByQuotationId(long quotationId) {
        return itemMapper.selectByQuotationId(quotationId).stream()
                .map(QuotationItemPO::toView)
                .toList();
    }

    @Override
    public Map<Long, List<QuotationItemView>> findItemsByQuotationIds(Collection<Long> quotationIds) {
        if (quotationIds == null || quotationIds.isEmpty()) {
            return Map.of();
        }
        List<QuotationItemPO> rows = itemMapper.selectByQuotationIds(Set.copyOf(quotationIds));
        Map<Long, List<QuotationItemView>> grouped = new LinkedHashMap<>();
        for (QuotationItemPO row : rows) {
            grouped.computeIfAbsent(row.getQuotationId(), _ -> new ArrayList<>())
                    .add(row.toView());
        }
        return Map.copyOf(grouped);
    }

    @Override
    public long countExpiringQuotations(long ownerUserId, LocalDate warningThresholdDate) {
        return quotationMapper.countExpiringByOwner(ownerUserId, warningThresholdDate);
    }

    @Override
    public QuotationPageView getExpiringQuotationPage(
            long ownerUserId,
            LocalDate warningThresholdDate,
            int pageNo,
            int pageSize) {
        long total = quotationMapper.countExpiringByOwner(ownerUserId, warningThresholdDate);
        if (total == 0L) {
            return new QuotationPageView(0L, List.of());
        }
        int offset = Math.max(0, (pageNo - 1) * pageSize);
        List<QuotationView> items = quotationMapper.selectExpiringByOwner(
                ownerUserId, warningThresholdDate, offset, pageSize).stream()
                .map(QuotationPO::toView)
                .toList();
        return new QuotationPageView(total, items);
    }

    @Override
    public boolean existsActiveByCustomerIdForUpdate(long customerId) {
        return quotationMapper.selectActiveIdByCustomerIdForUpdate(customerId) != null;
    }

    @Override
    public boolean existsActiveByOpportunityIdForUpdate(long opportunityId) {
        return quotationMapper.selectActiveIdByOpportunityIdForUpdate(opportunityId) != null;
    }

    @Override
    public boolean existsActiveItemByProductIdForUpdate(long productId) {
        return itemMapper.selectActiveIdByProductIdForUpdate(productId) != null;
    }
}

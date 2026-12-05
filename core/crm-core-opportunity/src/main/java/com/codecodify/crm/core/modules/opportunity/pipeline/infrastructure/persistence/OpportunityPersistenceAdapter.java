package com.codecodify.crm.core.modules.opportunity.pipeline.infrastructure.persistence;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.codecodify.crm.core.modules.opportunity.pipeline.application.dto.OpportunityItemView;
import com.codecodify.crm.core.modules.opportunity.pipeline.application.dto.OpportunityPageQuery;
import com.codecodify.crm.core.modules.opportunity.pipeline.application.dto.OpportunityPageView;
import com.codecodify.crm.core.modules.opportunity.pipeline.application.dto.OpportunityStatisticsView;
import com.codecodify.crm.core.modules.opportunity.pipeline.application.dto.OpportunityStatisticsView.StageAmount;
import com.codecodify.crm.core.modules.opportunity.pipeline.application.dto.OpportunityView;
import com.codecodify.crm.core.modules.opportunity.pipeline.application.port.OpportunityQueryPort;
import com.codecodify.crm.core.modules.opportunity.pipeline.domain.model.Opportunity;
import com.codecodify.crm.core.modules.opportunity.pipeline.domain.model.OpportunityItem;
import com.codecodify.crm.core.modules.opportunity.pipeline.domain.model.OpportunityItems;
import com.codecodify.crm.core.modules.opportunity.pipeline.domain.repository.OpportunityRepository;
import com.codecodify.crm.core.modules.opportunity.support.persistence.OpportunitySqlLikes;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * 外贸商机与意向产品明细仓储及查询端口的 MyBatis-Plus 持久化实现。
 */
@Repository
@RequiredArgsConstructor
public class OpportunityPersistenceAdapter implements OpportunityRepository, OpportunityQueryPort {

    private final OpportunityMapper opportunityMapper;
    private final OpportunityItemMapper itemMapper;

    @Override
    public Optional<Opportunity> lockById(long id) {
        return Optional.ofNullable(opportunityMapper.selectByIdForUpdate(id)).map(OpportunityPO::toDomain);
    }

    @Override
    public long create(Opportunity opportunity, long operator, Instant now) {
        if (opportunity.id() != null) {
            throw new IllegalArgumentException("新建商机不能已有 ID");
        }
        OpportunityPO row = OpportunityPO.fromNew(opportunity, operator, now);
        if (opportunityMapper.insert(row) != 1 || row.getId() == null) {
            throw new IllegalStateException("商机插入未返回有效 ID");
        }
        return row.getId();
    }

    @Override
    public boolean update(Opportunity opportunity, long operator, Instant now) {
        var update = Wrappers.<OpportunityPO>lambdaUpdate().eq(OpportunityPO::getId, opportunity.persistedId());
        for (var change : opportunity.changes()) {
            switch (change) {
                case NAME -> update.set(OpportunityPO::getName, opportunity.name());
                case CONTACT -> update.set(OpportunityPO::getContactId, opportunity.contactId());
                case STAGE_AND_CLOSE -> {
                    update.set(OpportunityPO::getStage, opportunity.stage().name());
                    update.set(OpportunityPO::getLoseReason, opportunity.loseReason());
                    update.set(OpportunityPO::getCloseTime, opportunity.closeTime());
                }
                case FORECAST -> {
                    update.set(OpportunityPO::getCurrency, opportunity.currency());
                    update.set(OpportunityPO::getExpectedAmount, opportunity.expectedAmount());
                    update.set(OpportunityPO::getWinRate, opportunity.winRate());
                    update.set(OpportunityPO::getExpectedCloseDate, opportunity.expectedCloseDate());
                }
                case OWNERSHIP -> {
                    update.set(OpportunityPO::getOwnerUserId, opportunity.ownerUserId());
                    update.set(OpportunityPO::getDeptId, opportunity.deptId());
                }
                case LAST_ACTIVITY -> update.set(OpportunityPO::getLastActivityTime, opportunity.lastActivityTime());
                case REMARK -> update.set(OpportunityPO::getRemark, opportunity.remark());
            }
        }
        update.set(OpportunityPO::getUpdater, operator).set(OpportunityPO::getUpdateTime, now);
        return opportunityMapper.update(null, update) > 0;
    }

    @Override
    public void replaceItems(long opportunityId, OpportunityItems items, long operator, Instant now) {
        itemMapper.logicalDeleteByOpportunityId(opportunityId, operator, now, now.toEpochMilli());
        if (items == null || items.isEmpty()) {
            return;
        }
        for (OpportunityItem item : items.asList()) {
            itemMapper.insert(OpportunityItemPO.fromNew(opportunityId, item, operator, now));
        }
    }

    @Override
    public int transferOpenOpportunitiesByCustomer(
            long customerId,
            Long fromUserId,
            long toUserId,
            Long toDeptId,
            long operator,
            Instant now) {
        return opportunityMapper.transferOpenByCustomer(
                customerId, fromUserId, toUserId, toDeptId, operator, now);
    }

    @Override
    public int rebindCustomerOpportunities(
            long sourceCustomerId,
            long targetCustomerId,
            Long targetOwnerUserId,
            Long targetDeptId,
            long operator,
            Instant now) {
        return opportunityMapper.rebindCustomerOpportunities(
                sourceCustomerId, targetCustomerId, targetOwnerUserId, targetDeptId, operator, now);
    }

    @Override
    public boolean delete(long id, long operator, Instant now) {
        long deletedMillis = now.toEpochMilli();
        itemMapper.logicalDeleteByOpportunityId(id, operator, now, deletedMillis);
        return opportunityMapper.logicalDeleteWithAudit(id, operator, now, deletedMillis) > 0;
    }

    @Override
    public Optional<OpportunityView> getOpportunity(long id) {
        return Optional.ofNullable(opportunityMapper.selectRawById(id)).map(OpportunityPO::toView);
    }

    @Override
    public OpportunityPageView getOpportunityPage(OpportunityPageQuery request) {
        OpportunityPageQuery query = request == null ? OpportunityPageQuery.defaultQuery() : request;
        LambdaQueryWrapper<OpportunityPO> condition = Wrappers.<OpportunityPO>lambdaQuery();
        if (query.customerId() != null) {
            condition.eq(OpportunityPO::getCustomerId, query.customerId());
        }
        if (query.stage() != null) {
            condition.eq(OpportunityPO::getStage, query.stage());
        }
        if (query.ownerUserId() != null) {
            condition.eq(OpportunityPO::getOwnerUserId, query.ownerUserId());
        }
        String pattern = OpportunitySqlLikes.containsPattern(query.keyword());
        if (pattern != null) {
            condition.apply("name LIKE {0} ESCAPE '\\\\'", pattern);
        }
        condition.orderByDesc(OpportunityPO::getId);

        long total = opportunityMapper.selectCount(condition);
        if (total == 0L) {
            return new OpportunityPageView(0L, List.of());
        }
        Page<OpportunityPO> page = opportunityMapper.selectPage(
                Page.of(query.pageNo(), query.pageSize(), false),
                condition);
        return new OpportunityPageView(
                total,
                page.getRecords().stream().map(OpportunityPO::toView).toList());
    }

    @Override
    public List<OpportunityItemView> listItemsByOpportunityId(long opportunityId) {
        return itemMapper.selectByOpportunityId(opportunityId).stream()
                .map(OpportunityItemPO::toView)
                .toList();
    }

    @Override
    public Map<Long, List<OpportunityItemView>> findItemsByOpportunityIds(Collection<Long> opportunityIds) {
        if (opportunityIds == null || opportunityIds.isEmpty()) {
            return Map.of();
        }
        List<OpportunityItemPO> rows = itemMapper.selectByOpportunityIds(Set.copyOf(opportunityIds));
        Map<Long, List<OpportunityItemView>> grouped = new LinkedHashMap<>();
        for (OpportunityItemPO row : rows) {
            grouped.computeIfAbsent(row.getOpportunityId(), _ -> new ArrayList<>())
                    .add(row.toView());
        }
        return Map.copyOf(grouped);
    }

    @Override
    public long countStagnantOpportunities(long ownerUserId, Instant stagnantThresholdTime) {
        return opportunityMapper.countStagnantByOwner(ownerUserId, stagnantThresholdTime);
    }

    @Override
    public OpportunityPageView getStagnantOpportunityPage(
            long ownerUserId,
            Instant stagnantThresholdTime,
            int pageNo,
            int pageSize) {
        long total = opportunityMapper.countStagnantByOwner(ownerUserId, stagnantThresholdTime);
        if (total == 0L) {
            return new OpportunityPageView(0L, List.of());
        }
        int offset = Math.max(0, (pageNo - 1) * pageSize);
        List<OpportunityView> items = opportunityMapper.selectStagnantByOwner(
                ownerUserId, stagnantThresholdTime, offset, pageSize).stream()
                .map(OpportunityPO::toView)
                .toList();
        return new OpportunityPageView(total, items);
    }

    @Override
    public boolean existsActiveByCustomerIdForUpdate(long customerId) {
        return opportunityMapper.selectActiveIdByCustomerIdForUpdate(customerId) != null;
    }

    @Override
    public boolean existsActiveItemByProductIdForUpdate(long productId) {
        return itemMapper.selectActiveIdByProductIdForUpdate(productId) != null;
    }

    @Override
    public OpportunityStatisticsView getStatistics(Instant startTime, Instant endTime) {
        List<StageAmount> funnel = opportunityMapper.selectFunnelRows(endTime).stream()
                .map(row -> new StageAmount(
                        row.stage(), row.currency(), row.opportunityCount(),
                        row.expectedAmount(), row.weightedAmount()))
                .toList();
        OpportunityMapper.OpportunityWinLossRow winLoss = opportunityMapper.selectWinLossRow(startTime, endTime);
        long wonCount = winLoss == null ? 0L : winLoss.wonCount();
        long lostCount = winLoss == null ? 0L : winLoss.lostCount();
        return new OpportunityStatisticsView(funnel, wonCount, lostCount);
    }
}

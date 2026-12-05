package com.codecodify.crm.core.modules.activity.followup.infrastructure.persistence;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.codecodify.crm.core.modules.activity.followup.application.dto.FollowUpPageQuery;
import com.codecodify.crm.core.modules.activity.followup.application.dto.FollowUpPageView;
import com.codecodify.crm.core.modules.activity.followup.application.dto.FollowUpPlanStatisticsView;
import com.codecodify.crm.core.modules.activity.followup.application.dto.FollowUpView;
import com.codecodify.crm.core.modules.activity.followup.application.port.FollowUpQueryPort;
import com.codecodify.crm.core.modules.activity.followup.domain.model.FollowUp;
import com.codecodify.crm.core.modules.activity.followup.domain.model.FollowUpBizType;
import com.codecodify.crm.core.modules.activity.followup.domain.repository.FollowUpRepository;
import com.codecodify.crm.core.modules.activity.support.persistence.ActivitySqlLikes;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * 销售跟进记录仓储与查询端口的 MyBatis-Plus 持久化实现。
 */
@Repository
@RequiredArgsConstructor
public class FollowUpPersistenceAdapter implements FollowUpRepository, FollowUpQueryPort {

    private final FollowUpMapper mapper;

    @Override
    public Optional<FollowUp> lockById(long id) {
        return Optional.ofNullable(mapper.selectByIdForUpdate(id)).map(FollowUpPO::toDomain);
    }

    @Override
    public long create(FollowUp followUp, long operator, Instant now) {
        if (followUp.id() != null) {
            throw new IllegalArgumentException("新建跟进记录不能已有 ID");
        }
        FollowUpPO row = FollowUpPO.fromNew(followUp, operator, now);
        if (mapper.insert(row) != 1 || row.getId() == null) {
            throw new IllegalStateException("跟进记录插入未返回有效 ID");
        }
        return row.getId();
    }

    @Override
    public boolean update(FollowUp followUp, long operator, Instant now) {
        var update = Wrappers.<FollowUpPO>lambdaUpdate().eq(FollowUpPO::getId, followUp.persistedId());
        for (var change : followUp.changes()) {
            switch (change) {
                case FOLLOW_UP_WAY -> update.set(FollowUpPO::getFollowUpWay, followUp.followUpWay().name());
                case CONTENT -> update.set(FollowUpPO::getContent, followUp.content());
                case CONTACT_ID -> update.set(FollowUpPO::getContactId, followUp.contactId());
                case NEXT_CONTACT_TIME -> update.set(FollowUpPO::getNextContactTime, followUp.nextContactTime());
            }
        }
        update.set(FollowUpPO::getUpdater, operator).set(FollowUpPO::getUpdateTime, now);
        return mapper.update(null, update) > 0;
    }

    @Override
    public boolean delete(long id, long operator, Instant now) {
        return mapper.logicalDeleteWithAudit(id, operator, now, now.toEpochMilli()) > 0;
    }

    @Override
    public int migrateByBiz(
            FollowUpBizType sourceBizType,
            long sourceBizId,
            FollowUpBizType targetBizType,
            long targetBizId,
            Long targetCustomerId,
            long operator,
            Instant now) {
        return mapper.migrateByBiz(
                sourceBizType.code(),
                sourceBizId,
                targetBizType.code(),
                targetBizId,
                targetCustomerId,
                operator,
                now);
    }

    @Override
    public int rebindCustomerFollowUps(long sourceCustomerId, long targetCustomerId, long operator, Instant now) {
        return mapper.rebindCustomerFollowUps(sourceCustomerId, targetCustomerId, operator, now);
    }

    @Override
    public boolean existsActiveByCustomerIdForUpdate(long customerId) {
        return mapper.selectActiveIdByCustomerIdForUpdate(customerId) != null;
    }

    @Override
    public boolean existsActiveByBizForUpdate(String bizType, long bizId) {
        return mapper.selectActiveIdByBizForUpdate(bizType, bizId) != null;
    }

    @Override
    public Optional<FollowUpView> getFollowUp(long id) {
        return Optional.ofNullable(mapper.selectById(id)).map(FollowUpPO::toView);
    }

    @Override
    public FollowUpPageView getFollowUpPage(FollowUpPageQuery query) {
        LambdaQueryWrapper<FollowUpPO> condition = Wrappers.<FollowUpPO>lambdaQuery();
        if (query.bizType() != null && !query.bizType().isBlank() && query.bizId() != null) {
            condition.eq(FollowUpPO::getBizType, query.bizType())
                    .eq(FollowUpPO::getBizId, query.bizId());
        } else if (query.customerId() != null) {
            condition.eq(FollowUpPO::getCustomerId, query.customerId());
        }
        if (query.contactId() != null) {
            condition.eq(FollowUpPO::getContactId, query.contactId());
        }
        if (query.followUpWay() != null && !query.followUpWay().isBlank()) {
            condition.eq(FollowUpPO::getFollowUpWay, query.followUpWay());
        }
        String pattern = ActivitySqlLikes.containsPattern(query.keyword());
        if (pattern != null) {
            condition.apply("content LIKE {0} ESCAPE '\\\\'", pattern);
        }
        condition.orderByDesc(FollowUpPO::getFollowUpTime)
                .orderByDesc(FollowUpPO::getId);

        long total = mapper.selectCount(condition);
        if (total == 0L) {
            return new FollowUpPageView(0L, List.of());
        }
        Page<FollowUpPO> page = mapper.selectPage(
                Page.of(query.pageNo(), query.pageSize(), false),
                condition);
        return new FollowUpPageView(
                total,
                page.getRecords().stream().map(FollowUpPO::toView).toList());
    }

    @Override
    public List<FollowUpView> listByBiz(String bizType, long bizId) {
        return mapper.selectByBiz(bizType, bizId).stream().map(FollowUpPO::toView).toList();
    }

    @Override
    public long countByOwnerAndTimeRange(long ownerUserId, Instant startTime, Instant endTime) {
        return mapper.countByOwnerAndTimeRange(ownerUserId, startTime, endTime);
    }

    @Override
    public FollowUpPlanStatisticsView getPlanStatistics(
            Instant startTime, Instant endTime, long currentUserId, Collection<Long> deptIds) {
        return new FollowUpPlanStatisticsView(
                mapper.countDuePlans(startTime, endTime, currentUserId, deptIds),
                mapper.countDonePlans(startTime, endTime, currentUserId, deptIds));
    }
}

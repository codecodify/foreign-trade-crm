package com.codecodify.crm.core.modules.inquiry.inbox.infrastructure.persistence;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.codecodify.crm.core.modules.inquiry.inbox.application.dto.InquiryFirstReplyView;
import com.codecodify.crm.core.modules.inquiry.inbox.application.dto.InquiryPageQuery;
import com.codecodify.crm.core.modules.inquiry.inbox.application.dto.InquiryPageView;
import com.codecodify.crm.core.modules.inquiry.inbox.application.dto.InquiryStatisticsView;
import com.codecodify.crm.core.modules.inquiry.inbox.application.dto.InquiryView;
import com.codecodify.crm.core.modules.inquiry.inbox.application.port.InquiryQueryPort;
import com.codecodify.crm.core.modules.inquiry.inbox.domain.model.Inquiry;
import com.codecodify.crm.core.modules.inquiry.inbox.domain.repository.InquiryRepository;
import com.codecodify.crm.core.modules.inquiry.support.persistence.InquirySqlLikes;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * 外贸询盘领域仓储与只读查询端口的 MyBatis-Plus 持久化实现。
 */
@Repository
@RequiredArgsConstructor
public class InquiryPersistenceAdapter implements InquiryRepository, InquiryQueryPort {

    private final InquiryMapper inquiryMapper;

    @Override
    public Optional<Inquiry> lockById(long id) {
        return Optional.ofNullable(inquiryMapper.selectByIdForUpdate(id)).map(InquiryPO::toDomain);
    }

    @Override
    public long create(Inquiry inquiry, long operator, Instant now) {
        if (inquiry.id() != null) {
            throw new IllegalArgumentException("新建询盘不能已有 ID");
        }
        InquiryPO row = InquiryPO.fromNew(inquiry, operator, now);
        if (inquiryMapper.insert(row) != 1 || row.getId() == null) {
            throw new IllegalStateException("询盘插入未返回有效 ID");
        }
        return row.getId();
    }

    @Override
    public boolean update(Inquiry inquiry, long operator, Instant now) {
        var update = Wrappers.<InquiryPO>lambdaUpdate().eq(InquiryPO::getId, inquiry.persistedId());
        for (var change : inquiry.changes()) {
            switch (change) {
                case GRADE -> {
                    update.set(InquiryPO::getGrade, inquiry.grade().name());
                    update.set(InquiryPO::getGradeReason, inquiry.gradeReason());
                }
                case STATUS -> update.set(InquiryPO::getStatus, inquiry.status().code());
                case ASSIGNMENT -> {
                    update.set(InquiryPO::getOwnerUserId, inquiry.ownerUserId());
                    update.set(InquiryPO::getDeptId, inquiry.deptId());
                    update.set(InquiryPO::getAssignRule, inquiry.assignRule());
                    update.set(InquiryPO::getAssignTime, inquiry.assignTime());
                    update.set(InquiryPO::getSlaDeadlineTime, inquiry.slaDeadlineTime());
                    update.set(InquiryPO::getFirstReplyAt, inquiry.firstReplyAt());
                }
                case CONVERSION -> {
                    update.set(InquiryPO::getLeadId, inquiry.leadId());
                    update.set(InquiryPO::getCustomerId, inquiry.customerId());
                    update.set(InquiryPO::getConvertTime, inquiry.convertTime());
                }
                case IGNORE_REASON -> update.set(InquiryPO::getIgnoreReason, inquiry.ignoreReason());
            }
        }
        update.set(InquiryPO::getUpdater, operator).set(InquiryPO::getUpdateTime, now);
        return inquiryMapper.update(null, update) > 0;
    }

    @Override
    public boolean claimPendingInquiryConditionally(
            long id,
            long ownerUserId,
            Long deptId,
            Instant assignTime,
            Instant slaDeadlineTime,
            long operator,
            Instant updateTime) {
        return inquiryMapper.claimPendingInquiryConditionally(
                id, ownerUserId, deptId, assignTime, slaDeadlineTime, operator, updateTime) == 1;
    }

    @Override
    public long countPendingReplyByOwner(long ownerUserId) {
        return inquiryMapper.countPendingReplyByOwner(ownerUserId);
    }

    @Override
    public boolean delete(long id, long operator, Instant now) {
        return inquiryMapper.logicalDeleteWithAudit(id, operator, now, now.toEpochMilli()) > 0;
    }

    @Override
    public Optional<InquiryView> getInquiry(long id) {
        return Optional.ofNullable(inquiryMapper.selectRawById(id)).map(InquiryPO::toView);
    }

    @Override
    public InquiryPageView getInquiryPage(InquiryPageQuery request) {
        InquiryPageQuery query = request == null ? InquiryPageQuery.defaultQuery() : request;
        LambdaQueryWrapper<InquiryPO> condition = Wrappers.<InquiryPO>lambdaQuery();
        if (query.status() != null) {
            condition.eq(InquiryPO::getStatus, query.status());
        }
        if (query.grade() != null) {
            condition.eq(InquiryPO::getGrade, query.grade());
        }
        if (query.source() != null) {
            condition.eq(InquiryPO::getSource, query.source());
        }
        if (query.ownerUserId() != null) {
            condition.eq(InquiryPO::getOwnerUserId, query.ownerUserId());
        }
        String pattern = InquirySqlLikes.containsPattern(query.keyword());
        if (pattern != null) {
            condition.apply("(subject LIKE {0} ESCAPE '\\\\' OR company_name LIKE {0} ESCAPE '\\\\' OR email LIKE {0} ESCAPE '\\\\')",
                    pattern, pattern, pattern);
        }
        condition.orderByDesc(InquiryPO::getId);

        long total = inquiryMapper.selectCount(condition);
        if (total == 0L) {
            return new InquiryPageView(0L, List.of());
        }
        Page<InquiryPO> page = inquiryMapper.selectPage(
                Page.of(query.pageNo(), query.pageSize(), false),
                condition);
        return new InquiryPageView(
                total,
                page.getRecords().stream().map(InquiryPO::toView).toList());
    }

    @Override
    public InquiryPageView getPendingPoolPage(InquiryPageQuery request) {
        InquiryPageQuery query = request == null ? InquiryPageQuery.defaultQuery() : request;
        long total = inquiryMapper.countPendingPoolInquiries();
        if (total == 0L) {
            return new InquiryPageView(0L, List.of());
        }
        int offset = Math.max(0, (query.pageNo() - 1) * query.pageSize());
        List<InquiryView> items = inquiryMapper.selectPendingPoolInquiries(offset, query.pageSize()).stream()
                .map(InquiryPO::toView)
                .toList();
        return new InquiryPageView(total, items);
    }

    @Override
    public long countSlaWarningInquiries(long ownerUserId, Instant warningThresholdTime) {
        return inquiryMapper.countSlaWarningByOwner(ownerUserId, warningThresholdTime);
    }

    @Override
    public InquiryPageView getSlaWarningInquiryPage(
            long ownerUserId,
            Instant warningThresholdTime,
            int pageNo,
            int pageSize) {
        long total = inquiryMapper.countSlaWarningByOwner(ownerUserId, warningThresholdTime);
        if (total == 0L) {
            return new InquiryPageView(0L, List.of());
        }
        int offset = Math.max(0, (pageNo - 1) * pageSize);
        List<InquiryView> items = inquiryMapper.selectSlaWarningByOwner(
                ownerUserId, warningThresholdTime, offset, pageSize).stream()
                .map(InquiryPO::toView)
                .toList();
        return new InquiryPageView(total, items);
    }

    @Override
    public boolean existsActiveByCustomerIdForUpdate(long customerId) {
        return inquiryMapper.selectActiveIdByCustomerForUpdate(customerId) != null;
    }

    @Override
    public boolean existsActiveByProductIdForUpdate(long productId) {
        return inquiryMapper.selectActiveIdByProductForUpdate(productId) != null;
    }

    @Override
    public boolean existsActiveByLeadIdForUpdate(long leadId) {
        return inquiryMapper.selectActiveIdByLeadForUpdate(leadId) != null;
    }

    @Override
    public InquiryStatisticsView getStatistics(Instant startTime, Instant endTime) {
        InquiryMapper.InquiryStatisticsRow row = inquiryMapper.selectStatisticsRow(startTime, endTime);
        if (row == null) {
            return InquiryStatisticsView.empty();
        }
        return new InquiryStatisticsView(
                row.createdCount(),
                row.ignoredCount(),
                row.validCount(),
                row.convertedCount(),
                row.repliedCount(),
                row.avgFirstReplySeconds(),
                null,
                0L);
    }

    @Override
    public List<InquiryFirstReplyView> listFirstReplies(Instant startTime, Instant endTime) {
        return inquiryMapper.selectFirstReplyRows(startTime, endTime).stream()
                .map(row -> new InquiryFirstReplyView(row.ownerUserId(), row.createTime(), row.firstReplyAt()))
                .toList();
    }

    @Override
    public int rebindCustomerInquiries(
            long sourceCustomerId,
            long targetCustomerId,
            Long targetOwnerUserId,
            Long targetDeptId,
            long operator,
            Instant now) {
        return inquiryMapper.rebindCustomerInquiries(
                sourceCustomerId, targetCustomerId, targetOwnerUserId, targetDeptId, operator, now);
    }

    @Override
    public long countActiveByOwner(long ownerUserId) {
        return inquiryMapper.countActiveByOwner(ownerUserId);
    }

    @Override
    public int reassignActiveByOwner(
            long fromUserId,
            long targetUserId,
            Long targetDeptId,
            long operator,
            Instant now) {
        return inquiryMapper.reassignActiveByOwner(fromUserId, targetUserId, targetDeptId, operator, now);
    }
}

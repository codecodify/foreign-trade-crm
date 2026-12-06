package com.codecodify.crm.core.modules.lead.lead.infrastructure.persistence;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.codecodify.crm.core.modules.lead.lead.application.dto.LeadPageQuery;
import com.codecodify.crm.core.modules.lead.lead.application.dto.LeadPageView;
import com.codecodify.crm.core.modules.lead.lead.application.dto.LeadView;
import com.codecodify.crm.core.modules.lead.lead.application.port.LeadQueryPort;
import com.codecodify.crm.core.modules.lead.lead.domain.model.Lead;
import com.codecodify.crm.core.modules.lead.lead.domain.repository.LeadRepository;
import com.codecodify.crm.core.modules.lead.support.persistence.LeadSqlLikes;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * 外贸线索领域仓储与只读查询端口的 MyBatis-Plus 持久化实现。
 */
@Repository
@RequiredArgsConstructor
public class LeadPersistenceAdapter implements LeadRepository, LeadQueryPort {

    private final LeadMapper leadMapper;

    @Override
    public Optional<Lead> lockById(long id) {
        return Optional.ofNullable(leadMapper.selectByIdForUpdate(id)).map(LeadPO::toDomain);
    }

    @Override
    public long create(Lead lead, long operator, Instant now) {
        if (lead.id() != null) {
            throw new IllegalArgumentException("新建线索不能已有 ID");
        }
        LeadPO row = LeadPO.fromNew(lead, operator, now);
        if (leadMapper.insert(row) != 1 || row.getId() == null) {
            throw new IllegalStateException("线索插入未返回有效 ID");
        }
        return row.getId();
    }

    @Override
    public boolean update(Lead lead, long operator, Instant now) {
        var update = Wrappers.<LeadPO>lambdaUpdate().eq(LeadPO::getId, lead.persistedId());
        for (var change : lead.changes()) {
            switch (change) {
                case NAME -> update.set(LeadPO::getName, lead.name());
                case CONTACT_PROFILE -> {
                    update.set(LeadPO::getContactName, lead.contactName());
                    update.set(LeadPO::getContactTitle, lead.contactTitle());
                    update.set(LeadPO::getEmail, lead.email());
                    update.set(LeadPO::getMobile, lead.mobile());
                    update.set(LeadPO::getWhatsapp, lead.whatsapp());
                    update.set(LeadPO::getWebsite, lead.website());
                    update.set(LeadPO::getCountryCode, lead.countryCode());
                }
                case SOURCE -> update.set(LeadPO::getSource, lead.source());
                case PRODUCT_INTENT -> update.set(LeadPO::getProductIntent, lead.productIntent());
                case LIFECYCLE -> {
                    update.set(LeadPO::getStatus, lead.status().code());
                    update.set(LeadPO::getDisqualifyReason, lead.disqualifyReason());
                    update.set(LeadPO::getCustomerId, lead.customerId());
                    update.set(LeadPO::getTransformTime, lead.transformTime());
                    update.set(LeadPO::getContactLastTime, lead.contactLastTime());
                    update.set(LeadPO::getContactNextTime, lead.contactNextTime());
                }
                case OWNERSHIP -> {
                    update.set(LeadPO::getOwnerUserId, lead.ownerUserId());
                    update.set(LeadPO::getDeptId, lead.deptId());
                }
                case REMARK -> update.set(LeadPO::getRemark, lead.remark());
            }
        }
        update.set(LeadPO::getUpdater, operator).set(LeadPO::getUpdateTime, now);
        return leadMapper.update(null, update) > 0;
    }

    @Override
    public boolean delete(long id, long operator, Instant now) {
        return leadMapper.logicalDeleteWithAudit(id, operator, now, now.toEpochMilli()) > 0;
    }

    @Override
    public Optional<LeadView> getLead(long id) {
        return Optional.ofNullable(leadMapper.selectRawById(id)).map(LeadPO::toView);
    }

    @Override
    public LeadPageView getLeadPage(LeadPageQuery request) {
        LeadPageQuery query = request == null ? LeadPageQuery.defaultQuery() : request;
        LambdaQueryWrapper<LeadPO> condition = Wrappers.<LeadPO>lambdaQuery();
        if (query.status() != null) {
            condition.eq(LeadPO::getStatus, query.status());
        }
        if (query.source() != null) {
            condition.eq(LeadPO::getSource, query.source());
        }
        if (query.ownerUserId() != null) {
            condition.eq(LeadPO::getOwnerUserId, query.ownerUserId());
        }
        String pattern = LeadSqlLikes.containsPattern(query.keyword());
        if (pattern != null) {
            condition.apply("(name LIKE {0} ESCAPE '\\\\' OR contact_name LIKE {0} ESCAPE '\\\\' OR email LIKE {0} ESCAPE '\\\\' OR mobile LIKE {0} ESCAPE '\\\\')",
                    pattern, pattern, pattern, pattern);
        }
        condition.orderByDesc(LeadPO::getId);

        long total = leadMapper.selectCount(condition);
        if (total == 0L) {
            return new LeadPageView(0L, List.of());
        }
        Page<LeadPO> page = leadMapper.selectPage(
                Page.of(query.pageNo(), query.pageSize(), false),
                condition);
        return new LeadPageView(
                total,
                page.getRecords().stream().map(LeadPO::toView).toList());
    }

    @Override
    public boolean existsActiveByCustomerIdForUpdate(long customerId) {
        return leadMapper.selectActiveIdByCustomerForUpdate(customerId) != null;
    }

    @Override
    public int rebindCustomerLeads(
            long sourceCustomerId,
            long targetCustomerId,
            Long targetOwnerUserId,
            Long targetDeptId,
            long operator,
            Instant now) {
        return leadMapper.rebindCustomerLeads(
                sourceCustomerId, targetCustomerId, targetOwnerUserId, targetDeptId, operator, now);
    }

    @Override
    public long countActiveByOwner(long ownerUserId) {
        return leadMapper.countActiveByOwner(ownerUserId);
    }

    @Override
    public int reassignActiveByOwner(
            long fromUserId,
            long targetUserId,
            Long targetDeptId,
            long operator,
            Instant now) {
        return leadMapper.reassignActiveByOwner(fromUserId, targetUserId, targetDeptId, operator, now);
    }
}

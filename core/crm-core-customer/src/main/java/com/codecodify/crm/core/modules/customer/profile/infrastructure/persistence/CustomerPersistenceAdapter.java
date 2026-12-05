package com.codecodify.crm.core.modules.customer.profile.infrastructure.persistence;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerPageQuery;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerPageView;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerSceneType;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerStatisticsView;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerView;
import com.codecodify.crm.core.modules.customer.profile.application.port.CustomerQueryPort;
import com.codecodify.crm.core.modules.customer.profile.domain.model.Customer;
import com.codecodify.crm.core.modules.customer.profile.domain.repository.CustomerRepository;
import com.codecodify.crm.core.modules.customer.support.persistence.CustomerSqlLikes;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * 客户仓储与查询端口的 MyBatis 实现。
 */
@Repository
@RequiredArgsConstructor
public class CustomerPersistenceAdapter implements CustomerRepository, CustomerQueryPort {

    private final CustomerMapper mapper;

    @Override
    public Optional<Customer> lockById(long id) {
        return Optional.ofNullable(mapper.selectByIdForUpdate(id)).map(CustomerPO::toDomain);
    }

    @Override
    public long create(Customer customer, long operator, Instant now) {
        if (customer.id() != null) {
            throw new IllegalArgumentException("新建客户不能已有 ID");
        }
        CustomerPO row = CustomerPO.fromNew(customer, operator, now);
        if (mapper.insert(row) != 1 || row.getId() == null) {
            throw new IllegalStateException("客户插入未返回有效 ID");
        }
        return row.getId();
    }

    @Override
    public boolean update(Customer customer, long operator, Instant now) {
        var update = Wrappers.<CustomerPO>lambdaUpdate().eq(CustomerPO::getId, customer.persistedId());
        for (var change : customer.changes()) {
            switch (change) {
                case NAME -> {
                    update.set(CustomerPO::getName, customer.name());
                    update.set(CustomerPO::getNormalizedName, customer.normalizedName());
                }
                case WEBSITE -> {
                    update.set(CustomerPO::getWebsite, customer.website());
                    update.set(CustomerPO::getDomain, customer.domain());
                }
                case COUNTRY_CODE -> update.set(CustomerPO::getCountryCode, customer.countryCode());
                case LEVEL -> update.set(CustomerPO::getLevel, customer.level().name());
                case STAGE -> update.set(CustomerPO::getStage, customer.stage().name());
                case SOURCE -> update.set(CustomerPO::getSource, customer.source());
                case TAGS -> update.set(CustomerPO::getTags, customer.tags());
                case OWNER -> {
                    update.set(CustomerPO::getOwnerUserId, customer.ownerUserId());
                    update.set(CustomerPO::getDeptId, customer.deptId());
                    update.set(CustomerPO::getOwnerTime, customer.ownerTime());
                }
                case POOL_STATE -> {
                    update.set(CustomerPO::getPreOwnerUserId, customer.preOwnerUserId());
                    update.set(CustomerPO::getPoolEnteredTime, customer.poolEnteredTime());
                    update.set(CustomerPO::getPoolReason, customer.poolReason());
                    update.set(CustomerPO::getPoolGroupId, customer.poolGroupId());
                }
                case DEAL_STATUS -> update.set(CustomerPO::getDealStatus, customer.dealStatus());
                case LOCK_STATUS -> update.set(CustomerPO::getLockStatus, customer.lockStatus());
                case CONTACT_TIME -> {
                    update.set(CustomerPO::getContactLastTime, customer.contactLastTime());
                    update.set(CustomerPO::getContactNextTime, customer.contactNextTime());
                }
                case REMARK -> update.set(CustomerPO::getRemark, customer.remark());
            }
        }
        update.set(CustomerPO::getUpdater, operator).set(CustomerPO::getUpdateTime, now);
        return mapper.update(null, update) > 0;
    }

    @Override
    public boolean updateSystemState(Customer customer, long operator, Instant now) {
        return mapper.updateSystemStateById(
                customer.persistedId(),
                customer.level().name(),
                customer.dealStatus(),
                customer.contactLastTime(),
                customer.contactNextTime(),
                operator,
                now) > 0;
    }

    @Override
    public boolean delete(long id, long operator, Instant now) {
        return mapper.logicalDeleteWithAudit(id, operator, now, now.toEpochMilli()) > 0;
    }

    @Override
    public boolean claimFromPoolConditionally(
            long customerId, long ownerUserId, Long deptId,
            Instant ownerTime, long operator, Instant updateTime) {
        return mapper.claimFromPoolConditionally(
                customerId, ownerUserId, deptId, ownerTime, operator, updateTime) > 0;
    }

    @Override
    public boolean putBackToPool(Customer customer, long operator, Instant now) {
        return mapper.putBackToPoolById(
                customer.persistedId(),
                customer.preOwnerUserId(),
                customer.poolEnteredTime(),
                customer.poolReason(),
                operator,
                now) > 0;
    }

    @Override
    public boolean updateLockStatus(Customer customer, long operator, Instant now) {
        return mapper.updateLockStatusById(
                customer.persistedId(),
                customer.lockStatus(),
                operator,
                now) > 0;
    }

    @Override
    public long countActivePrivateByOwner(long ownerUserId, boolean includeDealt) {
        return mapper.countActivePrivateByOwner(ownerUserId, includeDealt);
    }

    @Override
    public long countActiveLockedByOwner(long ownerUserId) {
        return mapper.countActiveLockedByOwner(ownerUserId);
    }

    @Override
    public boolean transferOwner(Customer customer, long operator, Instant now) {
        return mapper.transferOwnerById(
                customer.persistedId(),
                customer.ownerUserId(),
                customer.deptId(),
                customer.ownerTime(),
                customer.preOwnerUserId(),
                operator,
                now) > 0;
    }

    @Override
    public boolean updateMergedTarget(Customer target, long operator, Instant now) {
        return mapper.updateMergedTargetById(
                target.persistedId(),
                target.website(),
                target.domain(),
                target.countryCode(),
                target.level().name(),
                target.source(),
                target.tags(),
                target.dealStatus(),
                target.contactLastTime(),
                target.remark(),
                operator,
                now) > 0;
    }

    @Override
    public Optional<CustomerView> getCustomer(long id) {
        return Optional.ofNullable(mapper.selectRawById(id)).map(CustomerPO::toView);
    }

    @Override
    public Optional<CustomerView> lockCustomer(long id) {
        return Optional.ofNullable(mapper.selectByIdForUpdate(id)).map(CustomerPO::toView);
    }

    @Override
    public CustomerStatisticsView getStatistics(Instant startTime, Instant endTime, int rankingLimit) {
        return new CustomerStatisticsView(
                mapper.selectNewCustomerCount(startTime, endTime),
                mapper.selectLevelCountRows(endTime).stream()
                        .map(row -> new CustomerStatisticsView.LevelCount(row.level(), row.itemCount()))
                        .toList(),
                mapper.selectNewCustomerRankingRows(startTime, endTime, rankingLimit).stream()
                        .map(row -> new CustomerStatisticsView.OwnerCount(row.ownerUserId(), row.itemCount()))
                        .toList(),
                toLabelCounts(mapper.selectCountryCountRows(endTime)),
                toLabelCounts(mapper.selectSourceCountRows(endTime)));
    }

    private static List<CustomerStatisticsView.LabelCount> toLabelCounts(List<CustomerMapper.LabelCountRow> rows) {
        return rows.stream()
                .map(row -> new CustomerStatisticsView.LabelCount(row.label(), row.itemCount()))
                .toList();
    }

    @Override
    public List<CustomerView> getCustomers(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return mapper.selectRawByIds(Set.copyOf(ids)).stream().map(CustomerPO::toView).toList();
    }

    @Override
    public CustomerPageView getCustomerPage(CustomerPageQuery request, Long currentUserId) {
        CustomerPageQuery query = request == null ? CustomerPageQuery.defaultQuery() : request;
        LambdaQueryWrapper<CustomerPO> condition = buildPrivateCustomerQuery(query, currentUserId);
        Page<CustomerPO> page = mapper.selectPage(Page.of(query.pageNo(), query.pageSize()), condition);
        return new CustomerPageView(
                page.getTotal(),
                page.getRecords().stream().map(CustomerPO::toView).toList());
    }

    @Override
    public List<CustomerView> listCustomersForExport(CustomerPageQuery request, Long currentUserId, int maxRows) {
        CustomerPageQuery query = request == null ? CustomerPageQuery.defaultQuery() : request;
        LambdaQueryWrapper<CustomerPO> condition = buildPrivateCustomerQuery(query, currentUserId);
        Page<CustomerPO> page = mapper.selectPage(Page.of(1, maxRows, false), condition);
        return page.getRecords().stream().map(CustomerPO::toView).toList();
    }

    @Override
    public CustomerPageView getPoolCustomerPage(CustomerPageQuery request) {
        CustomerPageQuery query = request == null ? CustomerPageQuery.defaultQuery() : request;
        String level = hasText(query.level()) ? normalizeUpper(query.level()) : null;
        String stage = hasText(query.stage()) ? normalizeUpper(query.stage()) : null;
        String countryCode = hasText(query.countryCode()) ? trimOrNull(query.countryCode()) : null;
        String source = hasText(query.source()) ? trimOrNull(query.source()) : null;
        String pattern = CustomerSqlLikes.containsPattern(query.keyword());

        long total = mapper.countPoolCustomers(level, stage, countryCode, source, pattern);
        if (total == 0L) {
            return new CustomerPageView(0L, List.of());
        }
        int offset = Math.max(0, (query.pageNo() - 1) * query.pageSize());
        List<CustomerView> items = mapper.selectPoolCustomers(
                        level, stage, countryCode, source, pattern, offset, query.pageSize())
                .stream()
                .map(CustomerPO::toView)
                .toList();
        return new CustomerPageView(total, items);
    }

    @Override
    public List<CustomerView> listVisibleUnlockedPrivateCustomers() {
        var condition = Wrappers.<CustomerPO>lambdaQuery()
                .isNotNull(CustomerPO::getOwnerUserId)
                .eq(CustomerPO::getDealStatus, false)
                .eq(CustomerPO::getLockStatus, false)
                .orderByAsc(CustomerPO::getId);
        return mapper.selectList(condition).stream().map(CustomerPO::toView).toList();
    }

    @Override
    public List<CustomerView> listRecycleCandidates(int maxCandidates) {
        return mapper.selectRecycleCandidates(maxCandidates).stream().map(CustomerPO::toView).toList();
    }

    @Override
    public List<CustomerView> listActivePrivateByOwner(long ownerUserId) {
        return mapper.selectActivePrivateByOwner(ownerUserId).stream().map(CustomerPO::toView).toList();
    }

    private static LambdaQueryWrapper<CustomerPO> buildPrivateCustomerQuery(
            CustomerPageQuery query, Long currentUserId) {
        var condition = Wrappers.<CustomerPO>lambdaQuery()
                .isNotNull(CustomerPO::getOwnerUserId)
                .eq(hasText(query.level()), CustomerPO::getLevel, normalizeUpper(query.level()))
                .eq(hasText(query.stage()), CustomerPO::getStage, normalizeUpper(query.stage()))
                .eq(hasText(query.countryCode()), CustomerPO::getCountryCode, trimOrNull(query.countryCode()))
                .eq(hasText(query.source()), CustomerPO::getSource, trimOrNull(query.source()))
                .eq(query.ownerUserId() != null, CustomerPO::getOwnerUserId, query.ownerUserId())
                .eq(query.deptId() != null, CustomerPO::getDeptId, query.deptId())
                .eq(query.dealStatus() != null, CustomerPO::getDealStatus, query.dealStatus())
                .eq(query.lockStatus() != null, CustomerPO::getLockStatus, query.lockStatus());

        String pattern = CustomerSqlLikes.containsPattern(query.keyword());
        if (pattern != null) {
            condition.and(match -> match.apply("name LIKE {0} ESCAPE '\\\\'", pattern)
                    .or().apply("domain LIKE {0} ESCAPE '\\\\'", pattern));
        }

        switch (query.sceneType()) {
            case CustomerSceneType s when s != CustomerSceneType.ALL && currentUserId == null ->
                    condition.apply("1 = 0");
            case OWNED_BY_ME -> condition.eq(CustomerPO::getOwnerUserId, currentUserId);
            case PARTICIPATED_BY_ME -> condition.apply("""
                    EXISTS (SELECT 1 FROM sys_biz_member m \
                    WHERE m.biz_type = 'customer' AND m.biz_id = crm_customer.id \
                    AND m.user_id = {0} AND m.deleted_millis = 0)""", currentUserId);
            case SUBORDINATE -> condition.ne(CustomerPO::getOwnerUserId, currentUserId);
            case null, default -> {
                // ALL 场景直接使用数据权限拦截器注入的范围
            }
        }

        condition.orderByAsc(CustomerPO::getId);
        return condition;
    }

    private static boolean hasText(String text) {
        return text != null && !text.isBlank();
    }

    private static String trimOrNull(String text) {
        return text == null ? null : text.trim();
    }

    private static String normalizeUpper(String text) {
        return text == null ? null : text.trim().toUpperCase(Locale.ROOT);
    }
}

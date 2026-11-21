package com.codecodify.crm.core.modules.customer.profile.infrastructure.persistence;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerPageQuery;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerPageView;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerSceneType;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerView;
import com.codecodify.crm.core.modules.customer.profile.application.port.CustomerQueryPort;
import com.codecodify.crm.core.modules.customer.profile.domain.model.Customer;
import com.codecodify.crm.core.modules.customer.profile.domain.model.CustomerLevel;
import com.codecodify.crm.core.modules.customer.profile.domain.model.CustomerStage;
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
        return Optional.ofNullable(mapper.selectByIdForUpdate(id)).map(CustomerPersistenceAdapter::toDomain);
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
    public Optional<CustomerView> getCustomer(long id) {
        return Optional.ofNullable(mapper.selectRawById(id)).map(CustomerPersistenceAdapter::toView);
    }

    @Override
    public List<CustomerView> getCustomers(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return mapper.selectRawByIds(Set.copyOf(ids)).stream().map(CustomerPersistenceAdapter::toView).toList();
    }

    @Override
    public CustomerPageView getCustomerPage(CustomerPageQuery request, Long currentUserId) {
        CustomerPageQuery query = request == null ? CustomerPageQuery.defaultQuery() : request;
        LambdaQueryWrapper<CustomerPO> condition = buildPrivateCustomerQuery(query, currentUserId);
        Page<CustomerPO> page = mapper.selectPage(Page.of(query.pageNo(), query.pageSize()), condition);
        return new CustomerPageView(
                page.getTotal(),
                page.getRecords().stream().map(CustomerPersistenceAdapter::toView).toList());
    }

    @Override
    public List<CustomerView> listCustomersForExport(CustomerPageQuery request, Long currentUserId, int maxRows) {
        CustomerPageQuery query = request == null ? CustomerPageQuery.defaultQuery() : request;
        LambdaQueryWrapper<CustomerPO> condition = buildPrivateCustomerQuery(query, currentUserId);
        Page<CustomerPO> page = mapper.selectPage(Page.of(1, maxRows, false), condition);
        return page.getRecords().stream().map(CustomerPersistenceAdapter::toView).toList();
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

    private static Customer toDomain(CustomerPO row) {
        return Customer.restore(
                row.getId(),
                row.getName(),
                row.getNormalizedName(),
                row.getWebsite(),
                row.getDomain(),
                row.getCountryCode(),
                CustomerLevel.fromCodeOrDefault(row.getLevel()),
                CustomerStage.fromCodeOrDefault(row.getStage()),
                row.getSource(),
                row.getTags(),
                row.getOwnerUserId(),
                row.getDeptId(),
                row.getOwnerTime(),
                row.getPreOwnerUserId(),
                row.getPoolEnteredTime(),
                row.getPoolReason(),
                row.getPoolGroupId() == null ? 0L : row.getPoolGroupId(),
                Boolean.TRUE.equals(row.getDealStatus()),
                Boolean.TRUE.equals(row.getLockStatus()),
                row.getContactLastTime(),
                row.getContactNextTime(),
                row.getRemark());
    }

    private static CustomerView toView(CustomerPO row) {
        return new CustomerView(
                row.getId(),
                row.getName(),
                row.getWebsite(),
                row.getDomain(),
                row.getCountryCode(),
                row.getLevel(),
                row.getStage(),
                row.getSource(),
                row.getTags(),
                row.getOwnerUserId(),
                row.getDeptId(),
                row.getOwnerTime(),
                row.getPreOwnerUserId(),
                row.getPoolEnteredTime(),
                row.getPoolReason(),
                row.getPoolGroupId() == null ? 0L : row.getPoolGroupId(),
                Boolean.TRUE.equals(row.getDealStatus()),
                Boolean.TRUE.equals(row.getLockStatus()),
                row.getContactLastTime(),
                row.getContactNextTime(),
                row.getRemark(),
                row.getCreateTime(),
                null,
                null);
    }
}

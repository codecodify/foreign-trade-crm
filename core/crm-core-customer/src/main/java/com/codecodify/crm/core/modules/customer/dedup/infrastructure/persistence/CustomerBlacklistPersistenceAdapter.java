package com.codecodify.crm.core.modules.customer.dedup.infrastructure.persistence;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.codecodify.crm.core.modules.customer.dedup.application.dto.BlacklistPageQuery;
import com.codecodify.crm.core.modules.customer.dedup.application.dto.BlacklistPageView;
import com.codecodify.crm.core.modules.customer.dedup.application.dto.BlacklistView;
import com.codecodify.crm.core.modules.customer.dedup.application.dto.DedupMatchItem;
import com.codecodify.crm.core.modules.customer.dedup.application.port.CustomerBlacklistPort;
import com.codecodify.crm.core.modules.customer.dedup.application.port.CustomerDedupQueryPort;
import com.codecodify.crm.core.modules.customer.dedup.domain.model.BlacklistEntry;
import com.codecodify.crm.core.modules.customer.dedup.domain.model.BlacklistMatchType;
import com.codecodify.crm.core.modules.customer.dedup.domain.repository.CustomerBlacklistRepository;
import com.codecodify.crm.core.modules.customer.dedup.infrastructure.persistence.CustomerBlacklistMapper.ContactExactCandidateRow;
import com.codecodify.crm.core.modules.customer.dedup.infrastructure.persistence.CustomerBlacklistMapper.CustomerExactCandidateRow;
import com.codecodify.crm.core.modules.customer.support.persistence.CustomerSqlLikes;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * 客户建档黑名单仓储、黑名单查询端口与跨全公司查重查询端口的 MyBatis 实现。
 */
@Repository
@RequiredArgsConstructor
public class CustomerBlacklistPersistenceAdapter
        implements CustomerBlacklistRepository, CustomerBlacklistPort, CustomerDedupQueryPort {

    private final CustomerBlacklistMapper mapper;

    @Override
    public Optional<BlacklistEntry> lockById(long id) {
        return Optional.ofNullable(mapper.selectByIdForUpdate(id)).map(CustomerBlacklistPO::toDomain);
    }

    @Override
    public long create(BlacklistEntry entry, long operator, Instant now) {
        if (entry.id() != null) {
            throw new IllegalArgumentException("新建黑名单条目不能已有 ID");
        }
        CustomerBlacklistPO row = CustomerBlacklistPO.fromNew(entry, operator, now);
        if (mapper.insert(row) != 1 || row.getId() == null) {
            throw new IllegalStateException("黑名单插入未返回有效 ID");
        }
        return row.getId();
    }

    @Override
    public boolean update(BlacklistEntry entry, long operator, Instant now) {
        var update = Wrappers.<CustomerBlacklistPO>lambdaUpdate()
                .eq(CustomerBlacklistPO::getId, entry.persistedId());
        for (var change : entry.changes()) {
            switch (change) {
                case STATUS -> update.set(CustomerBlacklistPO::getStatus, entry.status().code());
            }
        }
        update.set(CustomerBlacklistPO::getUpdater, operator).set(CustomerBlacklistPO::getUpdateTime, now);
        return mapper.update(null, update) > 0;
    }

    @Override
    public boolean delete(long id, long operator, Instant now) {
        return mapper.logicalDeleteWithAudit(id, operator, now, now.toEpochMilli()) > 0;
    }

    @Override
    public boolean existsActiveByTypeAndValue(BlacklistMatchType matchType, String normalizedValue) {
        return mapper.selectActiveIdByTypeAndValue(matchType.code(), normalizedValue) != null;
    }

    @Override
    public Optional<BlacklistView> getBlacklist(long id) {
        return Optional.ofNullable(mapper.selectById(id)).map(CustomerBlacklistPO::toView);
    }

    @Override
    public BlacklistPageView getBlacklistPage(BlacklistPageQuery request) {
        BlacklistPageQuery query = request == null ? BlacklistPageQuery.defaultQuery() : request;
        var condition = Wrappers.<CustomerBlacklistPO>lambdaQuery()
                .eq(query.matchType() != null, CustomerBlacklistPO::getMatchType, query.matchType())
                .eq(query.status() != null, CustomerBlacklistPO::getStatus, query.status());
        String pattern = CustomerSqlLikes.containsPattern(query.keyword());
        if (pattern != null) {
            condition.and(match -> match.apply("match_value LIKE {0} ESCAPE '\\\\'", pattern)
                    .or().apply("normalized_value LIKE {0} ESCAPE '\\\\'", pattern)
                    .or().apply("reason LIKE {0} ESCAPE '\\\\'", pattern));
        }
        condition.orderByAsc(CustomerBlacklistPO::getId);
        Page<CustomerBlacklistPO> page = mapper.selectPage(Page.of(query.pageNo(), query.pageSize()), condition);
        return new BlacklistPageView(
                page.getTotal(),
                page.getRecords().stream().map(CustomerBlacklistPO::toView).toList());
    }

    @Override
    public List<BlacklistView> findEnabledMatches(
            String normalizedEmail,
            Collection<String> enterpriseDomains,
            String normalizedCompanyName) {
        boolean noEmail = normalizedEmail == null || normalizedEmail.isBlank();
        boolean noDomain = enterpriseDomains == null || enterpriseDomains.isEmpty();
        boolean noName = normalizedCompanyName == null || normalizedCompanyName.isBlank();
        if (noEmail && noDomain && noName) {
            return List.of();
        }
        return mapper.selectEnabledMatches(
                        noEmail ? null : normalizedEmail,
                        noDomain ? Set.of() : Set.copyOf(enterpriseDomains),
                        noName ? null : normalizedCompanyName)
                .stream()
                .map(CustomerBlacklistPO::toView)
                .toList();
    }

    @Override
    public List<DedupMatchItem> findExactMatches(
            String normalizedCompanyName,
            Collection<String> enterpriseDomains,
            String normalizedEmail,
            String normalizedMobile,
            String normalizedWhatsapp,
            Long excludeCustomerId,
            Long excludeContactId,
            boolean forUpdate) {
        Set<String> domains = (enterpriseDomains == null || enterpriseDomains.isEmpty())
                ? Set.of()
                : Set.copyOf(enterpriseDomains);
        Set<String> phones = new LinkedHashSet<>(2);
        if (normalizedMobile != null && !normalizedMobile.isBlank()) {
            phones.add(normalizedMobile);
        }
        if (normalizedWhatsapp != null && !normalizedWhatsapp.isBlank()) {
            phones.add(normalizedWhatsapp);
        }

        List<DedupMatchItem> items = new ArrayList<>();
        Set<String> deduplicatedKeys = new LinkedHashSet<>();

        // 1. 客户主表维度（规范化公司名、网站主域名）
        if (normalizedCompanyName != null || !domains.isEmpty()) {
            List<CustomerExactCandidateRow> customerRows = forUpdate
                    ? mapper.selectCustomerExactMatchesForUpdate(normalizedCompanyName, domains, excludeCustomerId)
                    : mapper.selectCustomerExactMatches(normalizedCompanyName, domains, excludeCustomerId);
            for (CustomerExactCandidateRow row : customerRows) {
                if (normalizedCompanyName != null && Objects.equals(normalizedCompanyName, row.normalizedName())) {
                    addMatchIfAbsent(items, deduplicatedKeys, row.customerId(), row.customerName(),
                            row.ownerUserId(), row.deptId(), DedupMatchItem.DIM_COMPANY_NAME, row.customerName());
                }
                if (row.domain() != null && domains.contains(row.domain())) {
                    addMatchIfAbsent(items, deduplicatedKeys, row.customerId(), row.customerName(),
                            row.ownerUserId(), row.deptId(), DedupMatchItem.DIM_DOMAIN, row.domain());
                }
            }
        }

        // 2. 联系人子表维度（企业邮箱域名、完整邮箱、规范化电话与 WhatsApp 交叉匹配）
        if (!domains.isEmpty() || normalizedEmail != null || !phones.isEmpty()) {
            List<ContactExactCandidateRow> contactRows = forUpdate
                    ? mapper.selectContactExactMatchesForUpdate(domains, normalizedEmail, phones, excludeCustomerId, excludeContactId)
                    : mapper.selectContactExactMatches(domains, normalizedEmail, phones, excludeCustomerId, excludeContactId);
            for (ContactExactCandidateRow row : contactRows) {
                if (normalizedEmail != null && Objects.equals(normalizedEmail, row.normalizedEmail())) {
                    addMatchIfAbsent(items, deduplicatedKeys, row.customerId(), row.customerName(),
                            row.ownerUserId(), row.deptId(), DedupMatchItem.DIM_EMAIL, row.email());
                }
                if (row.emailDomain() != null && domains.contains(row.emailDomain())) {
                    addMatchIfAbsent(items, deduplicatedKeys, row.customerId(), row.customerName(),
                            row.ownerUserId(), row.deptId(), DedupMatchItem.DIM_DOMAIN, row.emailDomain());
                }
                if (!phones.isEmpty()) {
                    if (row.normalizedMobile() != null && phones.contains(row.normalizedMobile())) {
                        addMatchIfAbsent(items, deduplicatedKeys, row.customerId(), row.customerName(),
                                row.ownerUserId(), row.deptId(), DedupMatchItem.DIM_PHONE, row.mobile());
                    }
                    if (row.normalizedWhatsapp() != null && phones.contains(row.normalizedWhatsapp())) {
                        addMatchIfAbsent(items, deduplicatedKeys, row.customerId(), row.customerName(),
                                row.ownerUserId(), row.deptId(), DedupMatchItem.DIM_WHATSAPP, row.whatsapp());
                    }
                }
            }
        }

        return List.copyOf(items);
    }

    @Override
    public List<DedupMatchItem> findFuzzyCompanyMatches(
            String normalizedCompanyName,
            Collection<Long> excludeCustomerIds) {
        String pattern = CustomerSqlLikes.containsPattern(normalizedCompanyName);
        if (pattern == null) {
            return List.of();
        }
        Set<Long> excludes = (excludeCustomerIds == null || excludeCustomerIds.isEmpty())
                ? Set.of()
                : Set.copyOf(excludeCustomerIds);
        return mapper.selectFuzzyCompanyMatches(pattern, excludes).stream()
                .map(row -> new DedupMatchItem(
                        row.customerId(),
                        row.customerName(),
                        row.ownerUserId() != null ? DedupMatchItem.STATE_PRIVATE : DedupMatchItem.STATE_POOL,
                        row.ownerUserId(),
                        null,
                        row.deptId(),
                        null,
                        DedupMatchItem.DIM_COMPANY_NAME,
                        row.customerName()))
                .toList();
    }

    private static void addMatchIfAbsent(
            List<DedupMatchItem> target,
            Set<String> seenKeys,
            long customerId,
            String customerName,
            Long ownerUserId,
            Long deptId,
            String dimension,
            String rawMatchedValue) {
        String key = customerId + ":" + dimension;
        if (seenKeys.add(key)) {
            target.add(new DedupMatchItem(
                    customerId,
                    customerName,
                    ownerUserId != null ? DedupMatchItem.STATE_PRIVATE : DedupMatchItem.STATE_POOL,
                    ownerUserId,
                    null,
                    deptId,
                    null,
                    dimension,
                    rawMatchedValue));
        }
    }
}

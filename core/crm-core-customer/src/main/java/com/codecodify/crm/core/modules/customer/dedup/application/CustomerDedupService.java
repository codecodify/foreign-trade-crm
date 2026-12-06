package com.codecodify.crm.core.modules.customer.dedup.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.customer.CustomerErrorCodes;
import com.codecodify.crm.core.modules.customer.dedup.application.dto.BlacklistView;
import com.codecodify.crm.core.modules.customer.dedup.application.dto.DedupCheckQuery;
import com.codecodify.crm.core.modules.customer.dedup.application.dto.DedupCheckResult;
import com.codecodify.crm.core.modules.customer.dedup.application.dto.DedupCheckResult.BlacklistHitItem;
import com.codecodify.crm.core.modules.customer.dedup.application.dto.DedupMatchItem;
import com.codecodify.crm.core.modules.customer.dedup.application.port.CustomerBlacklistPort;
import com.codecodify.crm.core.modules.customer.dedup.application.port.CustomerDedupQueryPort;
import com.codecodify.crm.core.modules.customer.dedup.domain.model.BlacklistMatchType;
import com.codecodify.crm.core.modules.customer.dedup.domain.model.DedupCandidate;
import com.codecodify.crm.core.modules.customer.profile.application.port.CustomerDedupGuard;
import com.codecodify.crm.core.modules.system.api.dept.DeptApi;
import com.codecodify.crm.core.modules.system.api.dept.DeptDto;
import com.codecodify.crm.core.modules.system.api.sensitive.MaskingMode;
import com.codecodify.crm.core.modules.system.api.sensitive.SensitiveFormatter;
import com.codecodify.crm.core.modules.system.api.sensitive.SensitiveType;
import com.codecodify.crm.core.modules.system.api.user.UserApi;
import com.codecodify.crm.core.modules.system.api.user.UserDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.locks.ReentrantLock;
import java.util.stream.Collectors;

/**
 * 客户多字段规范化查重与建档黑名单拦截服务。
 * 同时实现 {@link CustomerDedupGuard} 端口，为客户建档/编辑与联系人新增/编辑提供前置防撞单与并发互斥保护。
 */
@Service
@RequiredArgsConstructor
public class CustomerDedupService implements CustomerDedupGuard {

    private static final String PERM_CONTACT_PLAIN = "customer:contact:plain";
    private static final int LOCK_STRIPES = 128;

    private final CustomerBlacklistPort blacklistPort;
    private final CustomerDedupQueryPort dedupQueryPort;
    private final UserApi userApi;
    private final DeptApi deptApi;
    private final SensitiveFormatter sensitiveFormatter;

    private final ReentrantLock[] stripedLocks = initLocks();

    private static ReentrantLock[] initLocks() {
        var locks = new ReentrantLock[LOCK_STRIPES];
        for (int i = 0; i < LOCK_STRIPES; i++) {
            locks[i] = new ReentrantLock();
        }
        return locks;
    }

    /**
     * 建档前主动查重：
     * 返回黑名单命中列表、精确重复列表与模糊相似列表，并对所有命中结果按 ALWAYS_MASKED 返回脱敏摘要。
     */
    @Transactional(readOnly = true)
    public DedupCheckResult check(DedupCheckQuery query) {
        if (query == null) {
            throw new InvalidParameterException("query 不能为空");
        }
        DedupCandidate candidate = DedupCandidate.of(
                query.companyName(),
                query.website(),
                query.email(),
                query.mobile(),
                query.whatsapp(),
                query.excludeCustomerId(),
                query.excludeContactId());
        candidate.assertNotEmpty();

        List<BlacklistHitItem> blacklistHits = findBlacklistHits(candidate);
        List<DedupMatchItem> rawExact = dedupQueryPort.findExactMatches(
                candidate.normalizedCompanyName(),
                candidate.enterpriseDomains(),
                candidate.normalizedEmail(),
                candidate.normalizedMobile(),
                candidate.normalizedWhatsapp(),
                candidate.excludeCustomerId(),
                candidate.excludeContactId(),
                false);

        Set<Long> fuzzyExcludes = new LinkedHashSet<>();
        if (candidate.excludeCustomerId() != null) {
            fuzzyExcludes.add(candidate.excludeCustomerId());
        }
        for (DedupMatchItem item : rawExact) {
            fuzzyExcludes.add(item.customerId());
        }

        List<DedupMatchItem> rawFuzzy = (candidate.normalizedCompanyName() != null
                && candidate.normalizedCompanyName().length() >= 2)
                ? dedupQueryPort.findFuzzyCompanyMatches(candidate.normalizedCompanyName(), fuzzyExcludes)
                : List.of();

        List<DedupMatchItem> exactMatches = enrichAndMaskMatches(rawExact);
        List<DedupMatchItem> fuzzyMatches = enrichAndMaskMatches(rawFuzzy);
        boolean blocked = !blacklistHits.isEmpty() || !exactMatches.isEmpty();
        return new DedupCheckResult(blocked, blacklistHits, exactMatches, fuzzyMatches);
    }

    @Override
    public void validateBeforeCustomerCreate(
            String companyName,
            String website,
            String contactEmail,
            String contactMobile,
            String contactWhatsapp) {
        DedupCandidate candidate = DedupCandidate.of(
                companyName, website, contactEmail, contactMobile, contactWhatsapp, null, null);
        acquireLocksForCurrentTransaction(candidate);
        assertNotBlacklistedOrDuplicated(candidate, null, null);
    }

    @Override
    @Transactional(readOnly = true)
    public PreviewDuplicateOutcome previewDuplicatesBeforeCustomerCreate(
            String companyName,
            String website,
            String contactEmail,
            String contactMobile,
            String contactWhatsapp) {
        DedupCandidate candidate = DedupCandidate.of(
                companyName, website, contactEmail, contactMobile, contactWhatsapp, null, null);
        if (!candidate.hasAnyCriterion()) {
            return PreviewDuplicateOutcome.NONE;
        }
        DedupCheckResult result = check(new DedupCheckQuery(
                companyName, website, contactEmail, contactMobile, contactWhatsapp, null, null));
        if (!result.blacklistHits().isEmpty()) {
            var hit = result.blacklistHits().getFirst();
            String reason = (hit.reason() == null || hit.reason().isBlank())
                    ? hit.maskedValue()
                    : hit.reason();
            return new PreviewDuplicateOutcome(true, "命中建档黑名单：" + reason);
        }
        if (!result.exactMatches().isEmpty()) {
            var match = result.exactMatches().getFirst();
            return new PreviewDuplicateOutcome(true, "精确查重命中已有客户：" + match.customerName());
        }
        if (!result.fuzzyMatches().isEmpty()) {
            var match = result.fuzzyMatches().getFirst();
            return new PreviewDuplicateOutcome(false, "存在相似名称客户：" + match.customerName());
        }
        return PreviewDuplicateOutcome.NONE;
    }

    @Override
    public void validateBeforeCustomerUpdate(long customerId, String companyName, String website) {
        DedupCandidate candidate = DedupCandidate.of(
                companyName, website, null, null, null, customerId, null);
        if (!candidate.hasAnyCriterion()) {
            return;
        }
        acquireLocksForCurrentTransaction(candidate);
        assertNotBlacklistedOrDuplicated(candidate, customerId, null);
    }

    @Override
    public void validateBeforeContactWrite(
            long customerId,
            Long excludeContactId,
            String email,
            String mobile,
            String whatsapp) {
        DedupCandidate candidate = DedupCandidate.of(
                null, null, email, mobile, whatsapp, customerId, excludeContactId);
        if (!candidate.hasAnyCriterion()) {
            return;
        }
        acquireLocksForCurrentTransaction(candidate);
        // 1. 先检查邮箱与企业邮箱域名是否命中黑名单
        if (!blacklistPort.findEnabledMatches(
                candidate.normalizedEmail(),
                candidate.enterpriseDomains(),
                null).isEmpty()) {
            throw new BusinessException(CustomerErrorCodes.CUSTOMER_BLACKLISTED);
        }
        // 2. 企业邮箱域名维度跨客户判重（排除所属 customerId，允许同一客户名下有多个相同企业域名的联系人）
        if (!candidate.enterpriseDomains().isEmpty()) {
            List<DedupMatchItem> domainHits = dedupQueryPort.findExactMatches(
                    null, candidate.enterpriseDomains(), null, null, null, customerId, excludeContactId, true);
            throwIfDuplicated(domainHits);
        }
        // 3. 完整邮箱、电话、WhatsApp 维度全量判重（仅排除正在编辑的 excludeContactId 本身）
        if (candidate.normalizedEmail() != null
                || candidate.normalizedMobile() != null
                || candidate.normalizedWhatsapp() != null) {
            List<DedupMatchItem> contactHits = dedupQueryPort.findExactMatches(
                    null, Set.of(), candidate.normalizedEmail(),
                    candidate.normalizedMobile(), candidate.normalizedWhatsapp(),
                    null, excludeContactId, true);
            throwIfDuplicated(contactHits);
        }
    }

    private void assertNotBlacklistedOrDuplicated(
            DedupCandidate candidate,
            Long excludeCustomerId,
            Long excludeContactId) {
        if (!blacklistPort.findEnabledMatches(
                candidate.normalizedEmail(),
                candidate.enterpriseDomains(),
                candidate.normalizedCompanyName()).isEmpty()) {
            throw new BusinessException(CustomerErrorCodes.CUSTOMER_BLACKLISTED);
        }
        List<DedupMatchItem> exactMatches = dedupQueryPort.findExactMatches(
                candidate.normalizedCompanyName(),
                candidate.enterpriseDomains(),
                candidate.normalizedEmail(),
                candidate.normalizedMobile(),
                candidate.normalizedWhatsapp(),
                excludeCustomerId,
                excludeContactId,
                true);
        throwIfDuplicated(exactMatches);
    }

    private static void throwIfDuplicated(List<DedupMatchItem> matches) {
        if (matches.isEmpty()) {
            return;
        }
        boolean anyPrivate = matches.stream().anyMatch(item -> !item.inPool());
        throw new BusinessException(anyPrivate
                ? CustomerErrorCodes.CUSTOMER_DUPLICATE_IN_PRIVATE
                : CustomerErrorCodes.CUSTOMER_DUPLICATE_IN_POOL);
    }

    private List<BlacklistHitItem> findBlacklistHits(DedupCandidate candidate) {
        List<BlacklistView> hits = blacklistPort.findEnabledMatches(
                candidate.normalizedEmail(),
                candidate.enterpriseDomains(),
                candidate.normalizedCompanyName());
        if (hits.isEmpty()) {
            return List.of();
        }
        List<BlacklistHitItem> result = new ArrayList<>(hits.size());
        for (BlacklistView hit : hits) {
            String displayValue = hit.matchType() == BlacklistMatchType.EMAIL.code()
                    ? sensitiveFormatter.format(SensitiveType.EMAIL, hit.matchValue(), MaskingMode.ALWAYS_MASKED, PERM_CONTACT_PLAIN)
                    : hit.matchValue();
            result.add(new BlacklistHitItem(hit.matchType(), displayValue, hit.reason()));
        }
        return List.copyOf(result);
    }

    private List<DedupMatchItem> enrichAndMaskMatches(List<DedupMatchItem> rawItems) {
        if (rawItems.isEmpty()) {
            return List.of();
        }
        Set<Long> ownerIds = rawItems.stream()
                .map(DedupMatchItem::ownerUserId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Set<Long> deptIds = rawItems.stream()
                .map(DedupMatchItem::deptId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<Long, String> userNicknames = ownerIds.isEmpty()
                ? Map.of()
                : userApi.getUsers(ownerIds).stream()
                        .collect(Collectors.toMap(UserDto::id, UserDto::nickname, (a, _) -> a));
        Map<Long, String> deptNames = deptIds.isEmpty()
                ? Map.of()
                : deptApi.getDepts(deptIds).stream()
                        .collect(Collectors.toMap(DeptDto::id, DeptDto::name, (a, _) -> a));

        List<DedupMatchItem> enriched = new ArrayList<>(rawItems.size());
        for (DedupMatchItem item : rawItems) {
            String ownerNickname = item.ownerUserId() == null ? null : userNicknames.get(item.ownerUserId());
            String deptName = (item.ownerUserId() == null || item.deptId() == null) ? null : deptNames.get(item.deptId());
            String maskedValue = maskMatchedDimensionValue(item.matchedDimension(), item.maskedMatchedValue());
            enriched.add(new DedupMatchItem(
                    item.customerId(),
                    item.customerName(),
                    item.ownershipState(),
                    item.ownerUserId(),
                    ownerNickname,
                    item.deptId(),
                    deptName,
                    item.matchedDimension(),
                    maskedValue));
        }
        return List.copyOf(enriched);
    }

    private String maskMatchedDimensionValue(String dimension, String rawValue) {
        if (rawValue == null) {
            return null;
        }
        return switch (dimension) {
            case DedupMatchItem.DIM_EMAIL ->
                    sensitiveFormatter.format(SensitiveType.EMAIL, rawValue, MaskingMode.ALWAYS_MASKED, PERM_CONTACT_PLAIN);
            case DedupMatchItem.DIM_PHONE ->
                    sensitiveFormatter.format(SensitiveType.MOBILE, rawValue, MaskingMode.ALWAYS_MASKED, PERM_CONTACT_PLAIN);
            case DedupMatchItem.DIM_WHATSAPP ->
                    sensitiveFormatter.format(SensitiveType.WHATSAPP, rawValue, MaskingMode.ALWAYS_MASKED, PERM_CONTACT_PLAIN);
            case null, default -> rawValue;
        };
    }

    /**
     * 对候选查重键对应的分段锁按固定升序加锁；
     * 若当前处于活跃数据库事务中，将解锁动作绑定到事务完成后（afterCompletion），
     * 确保并发建档事务严格在第一个事务提交落盘后才放行第二个事务做加锁查询查重。
     */
    private void acquireLocksForCurrentTransaction(DedupCandidate candidate) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return;
        }
        List<String> keys = candidate.sortedLockKeys();
        if (keys.isEmpty()) {
            return;
        }
        TreeSet<Integer> stripeIndices = new TreeSet<>();
        for (String key : keys) {
            stripeIndices.add(Math.floorMod(key.hashCode(), LOCK_STRIPES));
        }
        List<ReentrantLock> acquired = new ArrayList<>(stripeIndices.size());
        for (int idx : stripeIndices) {
            ReentrantLock lock = stripedLocks[idx];
            lock.lock();
            acquired.add(lock);
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                for (int i = acquired.size() - 1; i >= 0; i--) {
                    acquired.get(i).unlock();
                }
            }
        });
    }
}

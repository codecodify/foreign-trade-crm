package com.codecodify.crm.core.modules.customer.dedup.domain.model;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.customer.CustomerErrorCodes;
import com.codecodify.crm.core.modules.customer.profile.domain.model.CustomerNormalizer;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 查重特征领域值对象：统一封装待查重客户/联系人的规范化维度（公司名、网站域名、完整邮箱、非公共企业邮箱域名、
 * 规范化电话与 WhatsApp），并提供多字段 OR 查重维度集合与并发串行锁键计算。
 */
public record DedupCandidate(
        String normalizedCompanyName,
        String websiteDomain,
        String normalizedEmail,
        String enterpriseEmailDomain,
        String normalizedMobile,
        String normalizedWhatsapp,
        Long excludeCustomerId,
        Long excludeContactId) {

    /** 从原始输入字段构造规范化查重候选值对象。 */
    public static DedupCandidate of(
            String rawCompanyName,
            String rawWebsite,
            String rawEmail,
            String rawMobile,
            String rawWhatsapp,
            Long excludeCustomerId,
            Long excludeContactId) {
        return new DedupCandidate(
                CustomerNormalizer.normalizeCompanyName(rawCompanyName),
                CustomerNormalizer.extractDomain(rawWebsite),
                CustomerNormalizer.normalizeEmail(rawEmail),
                CustomerNormalizer.extractEnterpriseEmailDomain(rawEmail),
                CustomerNormalizer.normalizePhone(rawMobile),
                CustomerNormalizer.normalizePhone(rawWhatsapp),
                excludeCustomerId,
                excludeContactId
        );
    }

    /** 是否包含至少一个有效的查重维度。 */
    public boolean hasAnyCriterion() {
        return normalizedCompanyName != null
                || websiteDomain != null
                || normalizedEmail != null
                || enterpriseEmailDomain != null
                || normalizedMobile != null
                || normalizedWhatsapp != null;
    }

    /** 主动查重时要求至少提供一个非空查重条件，否则抛出 DEDUP_INPUT_EMPTY。 */
    public void assertNotEmpty() {
        if (!hasAnyCriterion()) {
            throw new BusinessException(CustomerErrorCodes.DEDUP_INPUT_EMPTY);
        }
    }

    /** 返回参与域名判重的企业域名集合（包含公司网站域名与非公共邮箱的企业域名）。 */
    public Set<String> enterpriseDomains() {
        Set<String> domains = new LinkedHashSet<>(2);
        if (websiteDomain != null) {
            domains.add(websiteDomain);
        }
        if (enterpriseEmailDomain != null) {
            domains.add(enterpriseEmailDomain);
        }
        return Set.copyOf(domains);
    }

    /** 返回参与电话与 WhatsApp 交叉判重的规范化号码集合。 */
    public Set<String> normalizedPhones() {
        Set<String> phones = new LinkedHashSet<>(2);
        if (normalizedMobile != null) {
            phones.add(normalizedMobile);
        }
        if (normalizedWhatsapp != null) {
            phones.add(normalizedWhatsapp);
        }
        return Set.copyOf(phones);
    }

    /** 生成按字典序排列的查重并发互斥键，防止同一毫秒并发提交同名/同域名/同邮箱/同电话的新客户。 */
    public List<String> sortedLockKeys() {
        List<String> keys = new ArrayList<>(6);
        if (normalizedCompanyName != null) {
            keys.add("NAME:" + normalizedCompanyName);
        }
        for (String domain : enterpriseDomains()) {
            keys.add("DOMAIN:" + domain);
        }
        if (normalizedEmail != null) {
            keys.add("EMAIL:" + normalizedEmail);
        }
        for (String phone : normalizedPhones()) {
            keys.add("PHONE:" + phone);
        }
        keys.sort(String::compareTo);
        return List.copyOf(keys);
    }
}

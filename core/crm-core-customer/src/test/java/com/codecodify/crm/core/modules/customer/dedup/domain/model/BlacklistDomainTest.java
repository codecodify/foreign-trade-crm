package com.codecodify.crm.core.modules.customer.dedup.domain.model;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.customer.CustomerErrorCodes;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 建档黑名单与查重候选领域模型单元测试。
 */
class BlacklistDomainTest {

    @Test
    void blacklistMatchTypeNormalizesValuesAndForbidsPublicEmailDomainsInDomainBlacklist() {
        BlacklistEntry emailEntry = BlacklistEntry.create(
                BlacklistMatchType.EMAIL, "  Spammer@Gmail.COM ", "垃圾推销", BlacklistStatus.ENABLED);
        assertThat(emailEntry.normalizedValue()).isEqualTo("spammer@gmail.com");

        BlacklistEntry domainEntry = BlacklistEntry.create(
                BlacklistMatchType.DOMAIN, "https://www.Bad-Competitor.de/about", "同行竞品", null);
        assertThat(domainEntry.normalizedValue()).isEqualTo("bad-competitor.de");
        assertThat(domainEntry.status()).isEqualTo(BlacklistStatus.ENABLED);

        BlacklistEntry companyEntry = BlacklistEntry.create(
                BlacklistMatchType.COMPANY_NAME, "Fraud Trading Co., Ltd.", "失信企业", BlacklistStatus.ENABLED);
        assertThat(companyEntry.normalizedValue()).isEqualTo("fraud trading");

        for (String publicDomain : new String[]{"gmail.com", "https://www.outlook.com", "qq.com", "163.com"}) {
            assertThatThrownBy(() -> BlacklistEntry.create(
                    BlacklistMatchType.DOMAIN, publicDomain, "误拉黑公共邮箱", BlacklistStatus.ENABLED))
                    .isInstanceOf(BusinessException.class)
                    .extracting(ex -> ((BusinessException) ex).getErrorCode())
                    .isEqualTo(CustomerErrorCodes.BLACKLIST_PUBLIC_DOMAIN_FORBIDDEN);
        }
    }

    @Test
    void dedupCandidateExtractsEnterpriseDomainsCrossPhonesAndRejectsAllEmptyInput() {
        DedupCandidate enterpriseCandidate = DedupCandidate.of(
                "Acme Tools Co., Ltd.",
                "https://www.acme-tools.de",
                "buyer@acme-group.de",
                "0049-89-123456",
                "+49 (170) 987654",
                null,
                null);
        assertThat(enterpriseCandidate.normalizedCompanyName()).isEqualTo("acme tools");
        assertThat(enterpriseCandidate.enterpriseDomains())
                .containsExactlyInAnyOrder("acme-tools.de", "acme-group.de");
        assertThat(enterpriseCandidate.normalizedPhones())
                .containsExactlyInAnyOrder("+4989123456", "+49170987654");
        assertThat(enterpriseCandidate.sortedLockKeys()).isNotEmpty();

        // 公共邮箱不应进入 enterpriseDomains，仅保留 normalizedEmail
        DedupCandidate publicEmailCandidate = DedupCandidate.of(
                null, null, "john.buyer@gmail.com", null, null, null, null);
        assertThat(publicEmailCandidate.normalizedEmail()).isEqualTo("john.buyer@gmail.com");
        assertThat(publicEmailCandidate.enterpriseEmailDomain()).isNull();
        assertThat(publicEmailCandidate.enterpriseDomains()).isEmpty();

        DedupCandidate emptyCandidate = DedupCandidate.of("  ", null, "", "---", null, null, null);
        assertThat(emptyCandidate.hasAnyCriterion()).isFalse();
        assertThatThrownBy(emptyCandidate::assertNotEmpty)
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(CustomerErrorCodes.DEDUP_INPUT_EMPTY);

        assertThatThrownBy(() -> BlacklistMatchType.fromCode(99))
                .isInstanceOf(InvalidParameterException.class);
    }
}

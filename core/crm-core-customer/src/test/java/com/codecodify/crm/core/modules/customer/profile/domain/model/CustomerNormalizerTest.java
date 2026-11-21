package com.codecodify.crm.core.modules.customer.profile.domain.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 客户与联系人规范化工具及公共邮箱后缀排除测试。
 */
class CustomerNormalizerTest {

    @Test
    void normalizesCompanyNameByStrippingPunctuationAndCommonSuffixes() {
        assertThat(CustomerNormalizer.normalizeCompanyName("Acme Tools Co., Ltd."))
                .isEqualTo("acme tools");
        assertThat(CustomerNormalizer.normalizeCompanyName("  ACME   TOOLS   LIMITED "))
                .isEqualTo("acme tools");
        assertThat(CustomerNormalizer.normalizeCompanyName("Bayern Precision GmbH"))
                .isEqualTo("bayern precision");
        assertThat(CustomerNormalizer.normalizeCompanyName("Global Trade Corp., Inc."))
                .isEqualTo("global trade");
        assertThat(CustomerNormalizer.normalizeCompanyName("Pacific Logistics Pty. Ltd."))
                .isEqualTo("pacific logistics");
        // 若公司名本身仅由后缀词组成，保留剥离前文本避免退化为空
        assertThat(CustomerNormalizer.normalizeCompanyName("Limited")).isEqualTo("limited");
        assertThat(CustomerNormalizer.normalizeCompanyName(null)).isNull();
        assertThat(CustomerNormalizer.normalizeCompanyName("   ")).isNull();
    }

    @Test
    void extractsDomainFromWebsiteUrlsAndRejectsInvalidInputs() {
        assertThat(CustomerNormalizer.extractDomain("https://www.Acme-Tools.de:8443/products?id=1"))
                .isEqualTo("acme-tools.de");
        assertThat(CustomerNormalizer.extractDomain("http://sub.example.co.uk/about#top"))
                .isEqualTo("sub.example.co.uk");
        assertThat(CustomerNormalizer.extractDomain("www.global-buyer.com"))
                .isEqualTo("global-buyer.com");
        assertThat(CustomerNormalizer.extractDomain("localhost")).isNull();
        assertThat(CustomerNormalizer.extractDomain("")).isNull();
        assertThat(CustomerNormalizer.extractDomain(null)).isNull();
    }

    @Test
    void normalizesEmailAndExcludesPublicEmailDomainsFromEnterpriseDomain() {
        assertThat(CustomerNormalizer.normalizeEmail("  John.Doe@Acme-Tools.DE "))
                .isEqualTo("john.doe@acme-tools.de");
        assertThat(CustomerNormalizer.extractEnterpriseEmailDomain("John.Doe@Acme-Tools.DE"))
                .isEqualTo("acme-tools.de");

        for (String publicEmail : new String[]{
                "buyer@gmail.com", "sales@OUTLOOK.COM", "contact@yahoo.com",
                "user@qq.com", "trade@163.com", "info@icloud.com", "boss@foxmail.com"}) {
            assertThat(CustomerNormalizer.extractEnterpriseEmailDomain(publicEmail))
                    .as("公共邮箱 %s 不应提取为企业域名", publicEmail)
                    .isNull();
        }
    }

    @Test
    void normalizesPhonesAndWhatsappToStandardDigitsAndE164Prefix() {
        assertThat(CustomerNormalizer.normalizePhone("+49 (0) 89-1234 5678"))
                .isEqualTo("+4908912345678");
        assertThat(CustomerNormalizer.normalizePhone("0086-138-1234-5678"))
                .isEqualTo("+8613812345678");
        assertThat(CustomerNormalizer.normalizePhone("138 1234 5678"))
                .isEqualTo("13812345678");
        assertThat(CustomerNormalizer.normalizePhone("---")).isNull();
        assertThat(CustomerNormalizer.normalizePhone(null)).isNull();
    }

    @Test
    void normalizesTagsBySplittingTrimmingAndDeduplicating() {
        assertThat(CustomerNormalizer.normalizeTags(" VIP , 展会客户 ，VIP,  德国市场 , "))
                .isEqualTo("VIP,展会客户,德国市场");
        assertThat(CustomerNormalizer.normalizeTags(" , ， ")).isNull();
        assertThat(CustomerNormalizer.normalizeTags(null)).isNull();
    }
}

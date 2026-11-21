package com.codecodify.crm.core.modules.system.sensitive.application;

import com.codecodify.crm.core.modules.system.api.sensitive.SensitiveType;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** 敏感字段静态打码规则测试。 */
class SensitiveMaskerTest {

    @Test
    void masksPhoneEmailWhatsappIdAndBankAccountConservatively() {
        assertThat(SensitiveMasker.mask(SensitiveType.MOBILE, null)).isNull();
        assertThat(SensitiveMasker.mask(SensitiveType.MOBILE, "")).isEqualTo("****");
        assertThat(SensitiveMasker.mask(SensitiveType.MOBILE, "13812345678")).isEqualTo("138****5678");
        assertThat(SensitiveMasker.mask(SensitiveType.MOBILE, "12345")).isEqualTo("1****5");
        assertThat(SensitiveMasker.mask(SensitiveType.MOBILE, "12")).isEqualTo("****");

        assertThat(SensitiveMasker.mask(SensitiveType.WHATSAPP, "+86 13812345678")).isEqualTo("+86 138****5678");
        assertThat(SensitiveMasker.mask(SensitiveType.WHATSAPP, "+8613812345678")).isEqualTo("+86****5678");

        assertThat(SensitiveMasker.mask(SensitiveType.EMAIL, "contact@abc.com")).isEqualTo("c***@abc.com");
        assertThat(SensitiveMasker.mask(SensitiveType.EMAIL, "bad-email")).isEqualTo("****");
        assertThat(SensitiveMasker.mask(SensitiveType.EMAIL, "@abc.com")).isEqualTo("****");
        assertThat(SensitiveMasker.mask(SensitiveType.EMAIL, "a@b@c.com")).isEqualTo("****");

        assertThat(SensitiveMasker.mask(SensitiveType.ID_CARD, "110101199001011234")).isEqualTo("110****1234");
        assertThat(SensitiveMasker.mask(SensitiveType.BANK_ACCOUNT, "6222021234567890")).isEqualTo("622****7890");
    }
}

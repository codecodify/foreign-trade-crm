package com.codecodify.crm.core.modules.system.company.domain.model;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.util.Objects;

/**
 * 企业抬头与收款银行账户设置（全局只有一份）：供业务员在导出报价单与形式发票（PI）时渲染。
 */
public record CompanyProfile(
        String companyName,
        String companyNameEn,
        String address,
        String addressEn,
        String phone,
        String email,
        String website,
        String taxNo,
        Long logoFileId,
        String defaultPiTerms,
        CompanyBankAccounts bankAccounts) {

    public CompanyProfile {
        companyName = normalizeOptional(companyName, 200, "companyName");
        companyNameEn = normalizeOptional(companyNameEn, 200, "companyNameEn");
        address = normalizeOptional(address, 500, "address");
        addressEn = normalizeOptional(addressEn, 500, "addressEn");
        phone = normalizeOptional(phone, 64, "phone");
        email = normalizeOptional(email, 128, "email");
        website = normalizeOptional(website, 255, "website");
        taxNo = normalizeOptional(taxNo, 100, "taxNo");
        if (logoFileId != null && logoFileId <= 0L) {
            throw new InvalidParameterException("logoFileId 必须大于 0");
        }
        defaultPiTerms = normalizeOptional(defaultPiTerms, 4000, "defaultPiTerms");
        Objects.requireNonNull(bankAccounts, "bankAccounts 不能为空");
    }

    public static CompanyProfile initial() {
        return new CompanyProfile(
                null, null, null, null, null, null, null, null, null, null, CompanyBankAccounts.empty());
    }

    private static String normalizeOptional(String raw, int maxLen, String fieldName) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.length() > maxLen) {
            throw new InvalidParameterException(fieldName + " 长度不能超过 " + maxLen + " 个字符");
        }
        return trimmed;
    }
}

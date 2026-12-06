package com.codecodify.crm.core.modules.system.company.domain.model;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * 企业多币种收款银行账户值对象。
 */
public record CompanyBankAccount(
        long id,
        String currency,
        String accountLabel,
        String beneficiaryName,
        String bankName,
        String bankAddress,
        String accountNo,
        String swiftCode,
        String iban,
        boolean isDefault,
        int sort,
        String remark) {

    private static final Pattern CURRENCY_PATTERN = Pattern.compile("^[A-Z]{3}$");

    public CompanyBankAccount {
        currency = normalizeCurrency(currency);
        accountLabel = requireText(accountLabel, 100);
        beneficiaryName = requireText(beneficiaryName, 200);
        bankName = requireText(bankName, 200);
        bankAddress = normalizeOptional(bankAddress, 300);
        accountNo = requireText(accountNo, 100);
        swiftCode = normalizeUpperOptional(swiftCode, 32);
        iban = normalizeUpperOptional(iban, 64);
        remark = normalizeOptional(remark, 255);
    }

    private static String normalizeCurrency(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new BusinessException(SystemErrorCodes.COMPANY_CURRENCY_INVALID);
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        if (!CURRENCY_PATTERN.matcher(normalized).matches()) {
            throw new BusinessException(SystemErrorCodes.COMPANY_CURRENCY_INVALID);
        }
        return normalized;
    }

    private static String requireText(String raw, int maxLen) {
        if (raw == null || raw.isBlank()) {
            throw new BusinessException(SystemErrorCodes.COMPANY_BANK_ACCOUNT_INVALID);
        }
        String trimmed = raw.trim();
        if (trimmed.length() > maxLen) {
            throw new InvalidParameterException("收款账户字段长度不能超过 " + maxLen + " 个字符");
        }
        return trimmed;
    }

    private static String normalizeOptional(String raw, int maxLen) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.length() > maxLen) {
            throw new InvalidParameterException("收款账户可选字段长度不能超过 " + maxLen + " 个字符");
        }
        return trimmed;
    }

    private static String normalizeUpperOptional(String raw, int maxLen) {
        String optional = normalizeOptional(raw, maxLen);
        return optional == null ? null : optional.toUpperCase(Locale.ROOT);
    }
}

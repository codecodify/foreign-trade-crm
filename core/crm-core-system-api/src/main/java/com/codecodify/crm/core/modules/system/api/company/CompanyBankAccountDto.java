package com.codecodify.crm.core.modules.system.api.company;

/**
 * 企业收款银行账户只读 DTO。
 */
public record CompanyBankAccountDto(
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
}

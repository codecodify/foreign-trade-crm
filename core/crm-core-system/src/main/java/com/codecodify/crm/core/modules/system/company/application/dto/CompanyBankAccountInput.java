package com.codecodify.crm.core.modules.system.company.application.dto;

/**
 * 更新收款银行账户输入项（id 为 0 表示新增）。
 */
public record CompanyBankAccountInput(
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

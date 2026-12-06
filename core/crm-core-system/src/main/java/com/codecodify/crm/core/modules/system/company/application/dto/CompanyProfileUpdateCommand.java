package com.codecodify.crm.core.modules.system.company.application.dto;

import java.util.List;

/**
 * 更新企业抬头与收款银行账户命令；bankAccounts 非 null 时整体替换现有收款账户列表。
 */
public record CompanyProfileUpdateCommand(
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
        List<CompanyBankAccountInput> bankAccounts) {

    public CompanyProfileUpdateCommand {
        if (bankAccounts != null) {
            bankAccounts = List.copyOf(bankAccounts);
        }
    }
}

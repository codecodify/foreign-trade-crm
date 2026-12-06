package com.codecodify.crm.core.modules.system.api.company;

import java.util.List;
import java.util.Objects;

/**
 * 企业抬头与收款银行账户跨模块只读 DTO。
 */
public record CompanyProfileDto(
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
        List<CompanyBankAccountDto> bankAccounts) {

    public CompanyProfileDto {
        Objects.requireNonNull(bankAccounts, "bankAccounts 不能为空");
        bankAccounts = List.copyOf(bankAccounts);
    }
}

package com.codecodify.crm.core.modules.system.company.application.dto;

import java.util.List;
import java.util.Objects;

/**
 * 企业抬头与收款银行账户只读视图。
 */
public record CompanyProfileView(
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
        List<CompanyBankAccountView> bankAccounts) {

    public CompanyProfileView {
        Objects.requireNonNull(bankAccounts, "bankAccounts 不能为空");
        bankAccounts = List.copyOf(bankAccounts);
    }
}

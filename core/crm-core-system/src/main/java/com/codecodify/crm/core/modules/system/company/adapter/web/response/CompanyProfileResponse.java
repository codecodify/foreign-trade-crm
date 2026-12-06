package com.codecodify.crm.core.modules.system.company.adapter.web.response;

import com.codecodify.crm.core.modules.system.company.application.dto.CompanyBankAccountView;
import com.codecodify.crm.core.modules.system.company.application.dto.CompanyProfileView;

import java.util.List;

/**
 * 企业抬头与收款银行账户 HTTP 响应。
 */
public record CompanyProfileResponse(
        String companyName,
        String companyNameEn,
        String address,
        String addressEn,
        String phone,
        String email,
        String website,
        String taxNo,
        String logoFileId,
        String defaultPiTerms,
        List<BankAccountResponse> bankAccounts) {

    public static CompanyProfileResponse from(CompanyProfileView view) {
        return new CompanyProfileResponse(
                view.companyName(),
                view.companyNameEn(),
                view.address(),
                view.addressEn(),
                view.phone(),
                view.email(),
                view.website(),
                view.taxNo(),
                view.logoFileId() == null ? null : Long.toString(view.logoFileId()),
                view.defaultPiTerms(),
                view.bankAccounts().stream().map(BankAccountResponse::from).toList());
    }

    public record BankAccountResponse(
            String id,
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

        static BankAccountResponse from(CompanyBankAccountView item) {
            return new BankAccountResponse(
                    Long.toString(item.id()),
                    item.currency(),
                    item.accountLabel(),
                    item.beneficiaryName(),
                    item.bankName(),
                    item.bankAddress(),
                    item.accountNo(),
                    item.swiftCode(),
                    item.iban(),
                    item.isDefault(),
                    item.sort(),
                    item.remark());
        }
    }
}

package com.codecodify.crm.core.modules.system.company.adapter.api;

import com.codecodify.crm.core.modules.system.api.company.CompanyBankAccountDto;
import com.codecodify.crm.core.modules.system.api.company.CompanyProfileApi;
import com.codecodify.crm.core.modules.system.api.company.CompanyProfileDto;
import com.codecodify.crm.core.modules.system.company.application.CompanyProfileService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 企业抬头与收款银行账户对外 API 实现。
 */
@Service
@RequiredArgsConstructor
public class CompanyProfileApiImpl implements CompanyProfileApi {

    private final CompanyProfileService companyProfileService;

    @Override
    public CompanyProfileDto getCompanyProfile() {
        var view = companyProfileService.getProfile();
        return new CompanyProfileDto(
                view.companyName(),
                view.companyNameEn(),
                view.address(),
                view.addressEn(),
                view.phone(),
                view.email(),
                view.website(),
                view.taxNo(),
                view.logoFileId(),
                view.defaultPiTerms(),
                view.bankAccounts().stream()
                        .map(acc -> new CompanyBankAccountDto(
                                acc.id(),
                                acc.currency(),
                                acc.accountLabel(),
                                acc.beneficiaryName(),
                                acc.bankName(),
                                acc.bankAddress(),
                                acc.accountNo(),
                                acc.swiftCode(),
                                acc.iban(),
                                acc.isDefault(),
                                acc.sort(),
                                acc.remark()))
                        .toList());
    }
}

package com.codecodify.crm.core.modules.system.company.adapter.web.request;

import com.codecodify.crm.core.modules.system.company.application.dto.CompanyBankAccountInput;
import com.codecodify.crm.core.modules.system.company.application.dto.CompanyProfileUpdateCommand;
import com.codecodify.crm.core.modules.system.support.web.binding.HttpIds;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 更新企业抬头与收款银行账户请求体。
 */
public record CompanyProfileUpdateRequest(
        @Size(max = 200, message = "companyName 长度不能超过 200 个字符") String companyName,
        @Size(max = 200, message = "companyNameEn 长度不能超过 200 个字符") String companyNameEn,
        @Size(max = 500, message = "address 长度不能超过 500 个字符") String address,
        @Size(max = 500, message = "addressEn 长度不能超过 500 个字符") String addressEn,
        @Size(max = 64, message = "phone 长度不能超过 64 个字符") String phone,
        @Size(max = 128, message = "email 长度不能超过 128 个字符") String email,
        @Size(max = 255, message = "website 长度不能超过 255 个字符") String website,
        @Size(max = 100, message = "taxNo 长度不能超过 100 个字符") String taxNo,
        String logoFileId,
        @Size(max = 4000, message = "defaultPiTerms 长度不能超过 4000 个字符") String defaultPiTerms,
        @Size(max = 20, message = "bankAccounts 最多 20 条") @Valid List<BankAccountRequest> bankAccounts) {

    public CompanyProfileUpdateCommand toCommand() {
        Long parsedLogoId = (logoFileId == null || logoFileId.isBlank())
                ? null
                : HttpIds.parseText(logoFileId, "logoFileId");
        return new CompanyProfileUpdateCommand(
                companyName,
                companyNameEn,
                address,
                addressEn,
                phone,
                email,
                website,
                taxNo,
                parsedLogoId,
                defaultPiTerms,
                bankAccounts == null ? null : bankAccounts.stream().map(BankAccountRequest::toInput).toList());
    }

    public record BankAccountRequest(
            String id,
            @NotBlank(message = "currency 不能为空")
            @Pattern(regexp = "[A-Za-z]{3}", message = "currency 须为 3 位 ISO 4217 币种代码") String currency,
            @NotBlank(message = "accountLabel 不能为空")
            @Size(max = 100, message = "accountLabel 长度不能超过 100") String accountLabel,
            @NotBlank(message = "beneficiaryName 不能为空")
            @Size(max = 200, message = "beneficiaryName 长度不能超过 200") String beneficiaryName,
            @NotBlank(message = "bankName 不能为空")
            @Size(max = 200, message = "bankName 长度不能超过 200") String bankName,
            @Size(max = 300, message = "bankAddress 长度不能超过 300") String bankAddress,
            @NotBlank(message = "accountNo 不能为空")
            @Size(max = 100, message = "accountNo 长度不能超过 100") String accountNo,
            @Size(max = 32, message = "swiftCode 长度不能超过 32") String swiftCode,
            @Size(max = 64, message = "iban 长度不能超过 64") String iban,
            Boolean isDefault,
            Integer sort,
            @Size(max = 255, message = "remark 长度不能超过 255") String remark) {

        CompanyBankAccountInput toInput() {
            long parsedId = (id == null || id.isBlank()) ? 0L : HttpIds.parseText(id, "bankAccounts.id");
            return new CompanyBankAccountInput(
                    parsedId,
                    currency,
                    accountLabel,
                    beneficiaryName,
                    bankName,
                    bankAddress,
                    accountNo,
                    swiftCode,
                    iban,
                    Boolean.TRUE.equals(isDefault),
                    sort == null ? 0 : sort,
                    remark);
        }
    }
}

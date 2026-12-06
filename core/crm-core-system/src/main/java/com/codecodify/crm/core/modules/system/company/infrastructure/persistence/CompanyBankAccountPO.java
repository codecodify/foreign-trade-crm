package com.codecodify.crm.core.modules.system.company.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.codecodify.crm.core.modules.system.company.domain.model.CompanyBankAccount;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * 对应数据库表 {@code sys_company_bank_account}（企业多币种收款银行账户）。
 */
@Getter
@Setter
@NoArgsConstructor
@TableName("sys_company_bank_account")
public class CompanyBankAccountPO {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    private String currency;
    private String accountLabel;
    private String beneficiaryName;
    private String bankName;
    private String bankAddress;
    private String accountNo;
    private String swiftCode;
    private String iban;
    private Boolean isDefault;
    private Integer sort;
    private String remark;

    private Long creator;
    private Instant createTime;
    private Long updater;
    private Instant updateTime;

    @TableLogic
    private Long deletedMillis = 0L;

    static CompanyBankAccountPO fromNew(CompanyBankAccount acc, long operator, Instant now) {
        var row = new CompanyBankAccountPO();
        row.currency = acc.currency();
        row.accountLabel = acc.accountLabel();
        row.beneficiaryName = acc.beneficiaryName();
        row.bankName = acc.bankName();
        row.bankAddress = acc.bankAddress();
        row.accountNo = acc.accountNo();
        row.swiftCode = acc.swiftCode();
        row.iban = acc.iban();
        row.isDefault = acc.isDefault();
        row.sort = acc.sort();
        row.remark = acc.remark();
        row.creator = operator;
        row.createTime = now;
        row.updater = operator;
        row.updateTime = now;
        return row;
    }

    CompanyBankAccount toDomain() {
        return new CompanyBankAccount(
                id == null ? 0L : id,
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

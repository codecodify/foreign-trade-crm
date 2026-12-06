package com.codecodify.crm.core.modules.system.company.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.codecodify.crm.core.modules.system.company.domain.model.CompanyBankAccounts;
import com.codecodify.crm.core.modules.system.company.domain.model.CompanyProfile;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.List;

/**
 * 对应数据库表 {@code sys_company_profile}（企业抬头单行配置表，主键固定为 1）。
 */
@Getter
@Setter
@NoArgsConstructor
@TableName("sys_company_profile")
public class CompanyProfilePO {

    @TableId(value = "id", type = IdType.INPUT)
    private Long id;

    private String companyName;
    private String companyNameEn;
    private String address;
    private String addressEn;
    private String phone;
    private String email;
    private String website;
    private String taxNo;
    private Long logoFileId;
    private String defaultPiTerms;

    private Long creator;
    private Instant createTime;
    private Long updater;
    private Instant updateTime;

    @TableLogic
    private Long deletedMillis = 0L;

    CompanyProfile toDomain(List<CompanyBankAccountPO> bankRows) {
        return new CompanyProfile(
                companyName,
                companyNameEn,
                address,
                addressEn,
                phone,
                email,
                website,
                taxNo,
                logoFileId,
                defaultPiTerms,
                new CompanyBankAccounts(bankRows.stream().map(CompanyBankAccountPO::toDomain).toList()));
    }
}

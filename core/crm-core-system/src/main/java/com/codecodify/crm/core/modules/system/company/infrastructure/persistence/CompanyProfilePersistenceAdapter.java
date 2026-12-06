package com.codecodify.crm.core.modules.system.company.infrastructure.persistence;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.codecodify.crm.core.modules.system.company.domain.model.CompanyBankAccount;
import com.codecodify.crm.core.modules.system.company.domain.model.CompanyBankAccounts;
import com.codecodify.crm.core.modules.system.company.domain.model.CompanyProfile;
import com.codecodify.crm.core.modules.system.company.domain.repository.CompanyProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * 企业抬头与收款银行账户仓储适配器。
 */
@Repository
@RequiredArgsConstructor
public class CompanyProfilePersistenceAdapter implements CompanyProfileRepository {

    private static final long PROFILE_ID = 1L;

    private final CompanyProfileMapper profileMapper;
    private final CompanyBankAccountMapper accountMapper;

    @Override
    public Optional<CompanyProfile> lockProfile() {
        return Optional.ofNullable(profileMapper.selectByIdForUpdate(PROFILE_ID)).map(this::toDomain);
    }

    @Override
    public Optional<CompanyProfile> findProfile() {
        return Optional.ofNullable(profileMapper.selectById(PROFILE_ID)).map(this::toDomain);
    }

    @Override
    public void updateProfile(CompanyProfile profile, long operator, Instant now) {
        var update = Wrappers.<CompanyProfilePO>lambdaUpdate()
                .eq(CompanyProfilePO::getId, PROFILE_ID)
                .set(CompanyProfilePO::getCompanyName, profile.companyName())
                .set(CompanyProfilePO::getCompanyNameEn, profile.companyNameEn())
                .set(CompanyProfilePO::getAddress, profile.address())
                .set(CompanyProfilePO::getAddressEn, profile.addressEn())
                .set(CompanyProfilePO::getPhone, profile.phone())
                .set(CompanyProfilePO::getEmail, profile.email())
                .set(CompanyProfilePO::getWebsite, profile.website())
                .set(CompanyProfilePO::getTaxNo, profile.taxNo())
                .set(CompanyProfilePO::getLogoFileId, profile.logoFileId())
                .set(CompanyProfilePO::getDefaultPiTerms, profile.defaultPiTerms())
                .set(CompanyProfilePO::getUpdater, operator)
                .set(CompanyProfilePO::getUpdateTime, now);
        if (profileMapper.update(null, update) != 1) {
            throw new IllegalStateException("企业抬头配置行不存在或已删除，无法更新");
        }
    }

    @Override
    public void replaceBankAccounts(CompanyBankAccounts bankAccounts, long operator, Instant now) {
        Map<Long, CompanyBankAccountPO> activeById = new LinkedHashMap<>();
        for (CompanyBankAccountPO row : accountMapper.selectActiveAccounts()) {
            activeById.put(row.getId(), row);
        }
        for (CompanyBankAccount item : bankAccounts.items()) {
            CompanyBankAccountPO existing = item.id() > 0L ? activeById.remove(item.id()) : null;
            if (existing == null) {
                if (accountMapper.insert(CompanyBankAccountPO.fromNew(item, operator, now)) != 1) {
                    throw new IllegalStateException("新增收款银行账户失败：" + item.accountLabel());
                }
            } else {
                var update = Wrappers.<CompanyBankAccountPO>lambdaUpdate()
                        .eq(CompanyBankAccountPO::getId, existing.getId())
                        .set(CompanyBankAccountPO::getCurrency, item.currency())
                        .set(CompanyBankAccountPO::getAccountLabel, item.accountLabel())
                        .set(CompanyBankAccountPO::getBeneficiaryName, item.beneficiaryName())
                        .set(CompanyBankAccountPO::getBankName, item.bankName())
                        .set(CompanyBankAccountPO::getBankAddress, item.bankAddress())
                        .set(CompanyBankAccountPO::getAccountNo, item.accountNo())
                        .set(CompanyBankAccountPO::getSwiftCode, item.swiftCode())
                        .set(CompanyBankAccountPO::getIban, item.iban())
                        .set(CompanyBankAccountPO::getIsDefault, item.isDefault())
                        .set(CompanyBankAccountPO::getSort, item.sort())
                        .set(CompanyBankAccountPO::getRemark, item.remark())
                        .set(CompanyBankAccountPO::getUpdater, operator)
                        .set(CompanyBankAccountPO::getUpdateTime, now);
                if (accountMapper.update(null, update) != 1) {
                    throw new IllegalStateException("更新收款银行账户失败：" + item.accountLabel());
                }
            }
        }
        for (CompanyBankAccountPO removed : activeById.values()) {
            if (accountMapper.logicalDeleteWithAudit(removed.getId(), operator, now, now.toEpochMilli()) != 1) {
                throw new IllegalStateException("删除收款银行账户失败：" + removed.getAccountLabel());
            }
        }
    }

    private CompanyProfile toDomain(CompanyProfilePO row) {
        return row.toDomain(accountMapper.selectActiveAccounts());
    }
}

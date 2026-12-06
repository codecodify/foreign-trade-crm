package com.codecodify.crm.core.modules.system.company.domain.repository;

import com.codecodify.crm.core.modules.system.company.domain.model.CompanyBankAccounts;
import com.codecodify.crm.core.modules.system.company.domain.model.CompanyProfile;

import java.time.Instant;
import java.util.Optional;

/**
 * 企业抬头与收款银行账户仓储接口。
 */
public interface CompanyProfileRepository {

    Optional<CompanyProfile> lockProfile();

    Optional<CompanyProfile> findProfile();

    void updateProfile(CompanyProfile profile, long operator, Instant now);

    void replaceBankAccounts(CompanyBankAccounts bankAccounts, long operator, Instant now);
}

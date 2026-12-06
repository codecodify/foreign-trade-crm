package com.codecodify.crm.core.modules.system.company.application;

import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.system.company.application.dto.CompanyBankAccountInput;
import com.codecodify.crm.core.modules.system.company.application.dto.CompanyBankAccountView;
import com.codecodify.crm.core.modules.system.company.application.dto.CompanyProfileUpdateCommand;
import com.codecodify.crm.core.modules.system.company.application.dto.CompanyProfileView;
import com.codecodify.crm.core.modules.system.company.domain.model.CompanyBankAccount;
import com.codecodify.crm.core.modules.system.company.domain.model.CompanyBankAccounts;
import com.codecodify.crm.core.modules.system.company.domain.model.CompanyProfile;
import com.codecodify.crm.core.modules.system.company.domain.repository.CompanyProfileRepository;
import com.codecodify.crm.core.modules.system.support.audit.AuditOperatorResolver;
import com.codecodify.crm.core.modules.system.support.transaction.SystemWriteTransactions;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * 企业抬头与收款银行账户应用服务：提供企业抬头、Logo、默认 PI 条款及多币种收款账号维护。
 */
@Service
@RequiredArgsConstructor
public class CompanyProfileService {

    private final CompanyProfileRepository repository;
    private final Clock clock;
    private final AuditOperatorResolver operatorResolver;
    private final SystemWriteTransactions writeTransactions;

    /** 读取企业抬头与收款银行账户设置；配置行缺失时返回初始空状态。 */
    @Transactional(readOnly = true)
    public CompanyProfileView getProfile() {
        return toView(repository.findProfile().orElseGet(CompanyProfile::initial));
    }

    /** 在写锁保护下更新企业抬头与收款银行账户列表。 */
    public CompanyProfileView updateProfile(CompanyProfileUpdateCommand command) {
        Objects.requireNonNull(command, "CompanyProfileUpdateCommand 不能为空");
        return writeTransactions.required(() -> updateInTransaction(command));
    }

    private CompanyProfileView updateInTransaction(CompanyProfileUpdateCommand command) {
        CompanyProfile current = repository.lockProfile().orElseGet(CompanyProfile::initial);
        CompanyBankAccounts targetAccounts = command.bankAccounts() == null
                ? current.bankAccounts()
                : toBankAccounts(command.bankAccounts());

        CompanyProfile updated = new CompanyProfile(
                command.companyName(),
                command.companyNameEn(),
                command.address(),
                command.addressEn(),
                command.phone(),
                command.email(),
                command.website(),
                command.taxNo(),
                command.logoFileId(),
                command.defaultPiTerms(),
                targetAccounts);

        long operator = operatorResolver.resolve();
        Instant now = clock.instant();
        repository.updateProfile(updated, operator, now);
        if (command.bankAccounts() != null) {
            repository.replaceBankAccounts(targetAccounts, operator, now);
        }
        return toView(repository.findProfile().orElse(updated));
    }

    private static CompanyBankAccounts toBankAccounts(List<CompanyBankAccountInput> items) {
        return new CompanyBankAccounts(items.stream()
                .map(item -> {
                    if (item == null) {
                        throw new InvalidParameterException("bankAccounts 不能包含空元素");
                    }
                    return new CompanyBankAccount(
                            item.id(),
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
                })
                .toList());
    }

    private static CompanyProfileView toView(CompanyProfile profile) {
        return new CompanyProfileView(
                profile.companyName(),
                profile.companyNameEn(),
                profile.address(),
                profile.addressEn(),
                profile.phone(),
                profile.email(),
                profile.website(),
                profile.taxNo(),
                profile.logoFileId(),
                profile.defaultPiTerms(),
                profile.bankAccounts().items().stream()
                        .map(acc -> new CompanyBankAccountView(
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

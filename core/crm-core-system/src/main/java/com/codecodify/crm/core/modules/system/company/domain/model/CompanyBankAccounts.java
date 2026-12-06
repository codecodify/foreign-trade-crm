package com.codecodify.crm.core.modules.system.company.domain.model;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 企业收款银行账户集合对象：约束账户总数量及同一币种最多 1 个默认账户。
 */
public record CompanyBankAccounts(List<CompanyBankAccount> items) {

    public static final int MAX_ACCOUNTS = 20;

    public CompanyBankAccounts {
        Objects.requireNonNull(items, "bankAccounts 不能为空");
        if (items.size() > MAX_ACCOUNTS) {
            throw new BusinessException(SystemErrorCodes.COMPANY_BANK_COUNT_EXCEEDED);
        }
        Set<String> defaultCurrencies = new HashSet<>();
        for (CompanyBankAccount item : items) {
            Objects.requireNonNull(item, "bankAccounts 不能包含空元素");
            if (item.isDefault() && !defaultCurrencies.add(item.currency())) {
                throw new BusinessException(SystemErrorCodes.COMPANY_BANK_DEFAULT_DUPLICATED);
            }
        }
        items = List.copyOf(items);
    }

    public static CompanyBankAccounts empty() {
        return new CompanyBankAccounts(List.of());
    }
}

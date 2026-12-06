package com.codecodify.crm.core.modules.system.company.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;
import com.codecodify.crm.core.modules.system.company.application.dto.CompanyBankAccountInput;
import com.codecodify.crm.core.modules.system.company.application.dto.CompanyProfileUpdateCommand;
import com.codecodify.crm.core.modules.system.company.domain.model.CompanyBankAccount;
import com.codecodify.crm.core.modules.system.company.domain.model.CompanyBankAccounts;
import com.codecodify.crm.core.modules.system.company.domain.model.CompanyProfile;
import com.codecodify.crm.core.modules.system.company.domain.repository.CompanyProfileRepository;
import com.codecodify.crm.core.modules.system.support.transaction.SystemWriteTransactions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 企业抬头与收款银行账户应用服务单元测试。
 */
class CompanyProfileServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-06T08:00:00Z");

    private final CompanyProfileRepository repository = mock(CompanyProfileRepository.class);
    private CompanyProfileService service;

    @BeforeEach
    void setUp() {
        PlatformTransactionManager tm = mock(PlatformTransactionManager.class);
        when(tm.getTransaction(any())).thenAnswer(_ -> new SimpleTransactionStatus());
        service = new CompanyProfileService(
                repository,
                Clock.fixed(NOW, ZoneOffset.UTC),
                () -> 1L,
                new SystemWriteTransactions(tm));
    }

    @Test
    void getProfileReturnsEmptyInitialProfileWhenRowAbsent() {
        when(repository.findProfile()).thenReturn(Optional.empty());

        var view = service.getProfile();

        assertThat(view.companyName()).isNull();
        assertThat(view.bankAccounts()).isEmpty();
    }

    @Test
    void updateProfileRejectsMultipleDefaultAccountsForSameCurrency() {
        when(repository.lockProfile()).thenReturn(Optional.of(CompanyProfile.initial()));
        var command = new CompanyProfileUpdateCommand(
                "苏州光储科技",
                "Suzhou Solar Tech Co., Ltd.",
                "苏州工业园区",
                "SIP Suzhou",
                "+86-512-123456",
                "sales@solar.example",
                "https://solar.example",
                "91320500XXXX",
                null,
                "30% T/T in advance",
                List.of(
                        new CompanyBankAccountInput(
                                0L, "USD", "香港汇丰主户", "Suzhou Solar", "HSBC HK",
                                null, "123-456", "HSBCHKHHHKH", null, true, 1, null),
                        new CompanyBankAccountInput(
                                0L, "usd", "香港汇丰备户", "Suzhou Solar", "HSBC HK",
                                null, "999-888", "HSBCHKHHHKH", null, true, 2, null)));

        assertThatThrownBy(() -> service.updateProfile(command))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("默认收款账户")
                .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                        .isEqualTo(SystemErrorCodes.COMPANY_BANK_DEFAULT_DUPLICATED));
    }

    @Test
    void updateProfileNormalizesCurrencyAndReplacesBankAccounts() {
        CompanyProfile updated = new CompanyProfile(
                "苏州光储科技",
                "Suzhou Solar Tech Co., Ltd.",
                null, null, null, null, null, null, null, "100% T/T",
                new CompanyBankAccounts(List.of(new CompanyBankAccount(
                        11L, "USD", "汇丰美元户", "Suzhou Solar Tech Co., Ltd.",
                        "HSBC Hong Kong", null, "808-123456-838", "HSBCHKHHHKH", null, true, 1, null))));
        when(repository.lockProfile()).thenReturn(Optional.of(CompanyProfile.initial()));
        when(repository.findProfile()).thenReturn(Optional.of(updated));

        var view = service.updateProfile(new CompanyProfileUpdateCommand(
                "苏州光储科技",
                "Suzhou Solar Tech Co., Ltd.",
                null, null, null, null, null, null, null, "100% T/T",
                List.of(new CompanyBankAccountInput(
                        0L, "usd", "汇丰美元户", "Suzhou Solar Tech Co., Ltd.",
                        "HSBC Hong Kong", null, "808-123456-838", "HSBCHKHHHKH", null, true, 1, null))));

        verify(repository).updateProfile(any(CompanyProfile.class), eq(1L), eq(NOW));
        verify(repository).replaceBankAccounts(any(CompanyBankAccounts.class), eq(1L), eq(NOW));
        assertThat(view.companyNameEn()).isEqualTo("Suzhou Solar Tech Co., Ltd.");
        assertThat(view.bankAccounts()).hasSize(1);
        assertThat(view.bankAccounts().getFirst().currency()).isEqualTo("USD");
    }
}

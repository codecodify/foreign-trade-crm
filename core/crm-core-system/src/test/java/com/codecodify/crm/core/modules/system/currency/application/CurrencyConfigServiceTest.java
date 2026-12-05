package com.codecodify.crm.core.modules.system.currency.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;
import com.codecodify.crm.core.modules.system.currency.application.dto.CurrencyConfigUpdateCommand;
import com.codecodify.crm.core.modules.system.currency.application.dto.CurrencyConfigView;
import com.codecodify.crm.core.modules.system.currency.application.dto.ExchangeRateView;
import com.codecodify.crm.core.modules.system.currency.domain.model.CurrencyCode;
import com.codecodify.crm.core.modules.system.currency.domain.model.CurrencyConfig;
import com.codecodify.crm.core.modules.system.currency.domain.model.ExchangeRate;
import com.codecodify.crm.core.modules.system.currency.domain.model.ExchangeRates;
import com.codecodify.crm.core.modules.system.currency.domain.repository.CurrencyConfigRepository;
import com.codecodify.crm.testing.system.DirectSystemTransactions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** 应用用例只 mock 领域仓储：首次设置主币种、整体替换固定汇率，以及“内容没变就不写库”。 */
@ExtendWith(MockitoExtension.class)
class CurrencyConfigServiceTest {

    static final Instant NOW = Instant.parse("2026-11-22T10:00:00Z");

    @Mock CurrencyConfigRepository repository;

    CurrencyConfigService service;

    @BeforeEach
    void setUp() {
        service = new CurrencyConfigService(repository, Clock.fixed(NOW, ZoneOffset.UTC), () -> 7L,
                DirectSystemTransactions.stub());
    }

    @Test
    void getConfigFallsBackToInitialStateWhenRowIsMissing() {
        when(repository.findConfig()).thenReturn(Optional.empty());

        CurrencyConfigView view = service.getConfig();

        assertThat(view.mainCurrency()).isNull();
        assertThat(view.fixedRates()).isEmpty();
    }

    @Test
    void updateSetsMainCurrencyAndReplacesRatesOnFirstSave() {
        when(repository.lockConfig()).thenReturn(Optional.of(CurrencyConfig.initial()));

        CurrencyConfigView view = service.updateConfig(new CurrencyConfigUpdateCommand(
                "cny",
                List.of(new ExchangeRateView("EUR", new BigDecimal("7.8")),
                        new ExchangeRateView("USD", new BigDecimal("7.100000")))));

        verify(repository).updateMainCurrency(CurrencyCode.parse("CNY"), 7L, NOW);
        // 汇率按币种排序、统一 6 位小数后整体替换
        var captor = ArgumentCaptor.forClass(ExchangeRates.class);
        verify(repository).replaceFixedRates(captor.capture(), eq(7L), eq(NOW));
        assertThat(captor.getValue().items()).extracting(ExchangeRate::currency)
                .containsExactly(CurrencyCode.parse("EUR"), CurrencyCode.parse("USD"));
        assertThat(captor.getValue().rateOf(CurrencyCode.parse("USD")).orElseThrow()).isEqualByComparingTo("7.100000");
        assertThat(view.mainCurrency()).isEqualTo("CNY");
        assertThat(view.fixedRates()).hasSize(2);
    }

    @Test
    void updateKeepsUnsubmittedFieldsAndSkipsWriteWhenNothingChanges() {
        CurrencyConfig stored = CurrencyConfig.initial()
                .withMainCurrency(CurrencyCode.parse("CNY"))
                .withFixedRates(new ExchangeRates(List.of(ExchangeRate.of("USD", new BigDecimal("7.100000")))));
        when(repository.lockConfig()).thenReturn(Optional.of(stored));

        // 只提交与现状相同的主币种：不写库
        CurrencyConfigView sameMain = service.updateConfig(new CurrencyConfigUpdateCommand("CNY", null));
        assertThat(sameMain.fixedRates()).hasSize(1);
        verify(repository, never()).updateMainCurrency(any(), eq(7L), eq(NOW));

        // 只调整汇率：主币种保持不变，只替换汇率
        CurrencyConfigView ratesOnly = service.updateConfig(new CurrencyConfigUpdateCommand(
                null, List.of(new ExchangeRateView("USD", new BigDecimal("7.200000")))));
        assertThat(ratesOnly.mainCurrency()).isEqualTo("CNY");
        verify(repository, never()).updateMainCurrency(any(), any(Long.class), any());
        var captor = ArgumentCaptor.forClass(ExchangeRates.class);
        verify(repository).replaceFixedRates(captor.capture(), eq(7L), eq(NOW));
        assertThat(captor.getValue().rateOf(CurrencyCode.parse("USD")).orElseThrow()).isEqualByComparingTo("7.200000");

        // 传空列表表示清空全部固定汇率
        service.updateConfig(new CurrencyConfigUpdateCommand(null, List.of()));
        verify(repository).replaceFixedRates(ExchangeRates.empty(), 7L, NOW);
    }

    @Test
    void updateRejectsChangingMainCurrencyOrAddingRatesBeforeIt() {
        CurrencyConfig stored = CurrencyConfig.initial().withMainCurrency(CurrencyCode.parse("CNY"));
        when(repository.lockConfig()).thenReturn(Optional.of(stored));

        assertThatThrownBy(() -> service.updateConfig(new CurrencyConfigUpdateCommand("USD", null)))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.CURRENCY_MAIN_ALREADY_SET));

        when(repository.lockConfig()).thenReturn(Optional.of(CurrencyConfig.initial()));
        assertThatThrownBy(() -> service.updateConfig(new CurrencyConfigUpdateCommand(
                null, List.of(new ExchangeRateView("USD", BigDecimal.ONE)))))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.CURRENCY_MAIN_REQUIRED));

        assertThatThrownBy(() -> service.updateConfig(new CurrencyConfigUpdateCommand("RMB", null)))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.CURRENCY_CODE_INVALID));

        // 校验失败时只加了锁，没有任何写入
        verify(repository, never()).updateMainCurrency(any(), any(Long.class), any());
        verify(repository, never()).replaceFixedRates(any(), any(Long.class), any());
        verify(repository, never()).findConfig();
    }

    @Test
    void updateRejectsNullCommandWithoutTouchingTheRepository() {
        assertThatThrownBy(() -> service.updateConfig(null)).isInstanceOf(NullPointerException.class);
        verifyNoInteractions(repository);
    }
}

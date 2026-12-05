package com.codecodify.crm.core.modules.system.currency.domain.model;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 币种代码、固定汇率与企业币种设置的规则：格式校验、汇率精度、主币种只能设置一次。 */
class CurrencyConfigTest {

    @Test
    void currencyCodeAcceptsKnownIsoCodesAndRejectsTypos() {
        assertThat(CurrencyCode.parse(" cny ").value()).isEqualTo("CNY");
        assertThat(CurrencyCode.parse("USD").value()).isEqualTo("USD");

        // RMB 不是 ISO 4217 代码（人民币是 CNY）；ABC 格式合法但不是真实币种
        for (String invalid : List.of("RMB", "USDD", "ABC", "US", "")) {
            assertThatThrownBy(() -> CurrencyCode.parse(invalid))
                    .isInstanceOfSatisfying(BusinessException.class,
                            ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.CURRENCY_CODE_INVALID));
        }
    }

    @Test
    void exchangeRateRoundsToStorageScaleAndRejectsNonPositiveValues() {
        assertThat(ExchangeRate.of("usd", new BigDecimal("7.1234567")).rate()).isEqualByComparingTo("7.123457");
        assertThat(ExchangeRate.of("USD", new BigDecimal("7.1")).rate().scale()).isEqualTo(6);

        assertThatThrownBy(() -> ExchangeRate.of("USD", BigDecimal.ZERO))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.CURRENCY_RATE_INVALID));
        assertThatThrownBy(() -> ExchangeRate.of("USD", new BigDecimal("-1")))
                .isInstanceOf(BusinessException.class);
        // 整数位超过 DECIMAL(18,6) 的 12 位
        assertThatThrownBy(() -> ExchangeRate.of("USD", new BigDecimal("1000000000000")))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.CURRENCY_RATE_INVALID));
        assertThatThrownBy(() -> new ExchangeRate(null, BigDecimal.ONE))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.CURRENCY_CODE_INVALID));
    }

    @Test
    void exchangeRatesRejectDuplicatesAndConvertOnlyKnownCurrencies() {
        ExchangeRate usd = ExchangeRate.of("USD", new BigDecimal("7.100000"));
        ExchangeRate eur = ExchangeRate.of("EUR", new BigDecimal("7.800000"));
        ExchangeRates rates = new ExchangeRates(List.of(usd, eur));

        assertThatThrownBy(() -> new ExchangeRates(List.of(usd, ExchangeRate.of("USD", new BigDecimal("7.200000")))))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.CURRENCY_RATE_DUPLICATED));

        assertThat(rates.convert(CurrencyCode.parse("USD"), new BigDecimal("100")).orElseThrow())
                .isEqualByComparingTo("710.000000");
        assertThat(rates.convert(CurrencyCode.parse("GBP"), new BigDecimal("100"))).isEmpty();
        assertThat(ExchangeRates.empty().contains(CurrencyCode.parse("USD"))).isFalse();
    }

    @Test
    void mainCurrencyCanBeSetOnlyOnce() {
        CurrencyConfig initial = CurrencyConfig.initial();
        assertThat(initial.mainCurrency()).isNull();

        CurrencyConfig cny = initial.withMainCurrency(CurrencyCode.parse("CNY"));
        assertThat(cny.mainCurrency().value()).isEqualTo("CNY");
        // 重复提交同一币种不算修改
        assertThat(cny.withMainCurrency(CurrencyCode.parse("CNY"))).isSameAs(cny);
        // 换成别的币种被拒绝
        assertThatThrownBy(() -> cny.withMainCurrency(CurrencyCode.parse("USD")))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.CURRENCY_MAIN_ALREADY_SET));
    }

    @Test
    void fixedRatesNeedAMainCurrencyAndNeverIncludeIt() {
        ExchangeRates rates = new ExchangeRates(List.of(ExchangeRate.of("USD", new BigDecimal("7.100000"))));

        // 主币种未设置时不能维护汇率（清空除外）
        assertThatThrownBy(() -> CurrencyConfig.initial().withFixedRates(rates))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.CURRENCY_MAIN_REQUIRED));
        assertThat(CurrencyConfig.initial().withFixedRates(ExchangeRates.empty()).fixedRates().items()).isEmpty();

        // 汇率不能包含主币种自身
        ExchangeRates withMain = new ExchangeRates(List.of(
                ExchangeRate.of("USD", new BigDecimal("7.100000")),
                ExchangeRate.of("CNY", BigDecimal.ONE)));
        assertThatThrownBy(() -> CurrencyConfig.initial().withMainCurrency(CurrencyCode.parse("CNY")).withFixedRates(withMain))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.CURRENCY_RATE_FOR_MAIN));

        CurrencyConfig configured = CurrencyConfig.initial()
                .withMainCurrency(CurrencyCode.parse("CNY"))
                .withFixedRates(rates);
        assertThat(configured.fixedRates().items()).extracting(ExchangeRate::currency)
                .containsExactly(CurrencyCode.parse("USD"));
    }
}

package com.codecodify.crm.core.modules.system.currency.adapter.web.request;

import com.codecodify.crm.core.modules.system.currency.application.dto.CurrencyConfigUpdateCommand;
import com.codecodify.crm.core.modules.system.currency.application.dto.ExchangeRateView;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

/**
 * 更新企业币种设置请求；两个字段都可省略，省略表示本次不修改。
 *
 * @param mainCurrency 主币种（ISO 4217 代码，大小写不敏感）
 * @param fixedRates   固定汇率全量列表；传空列表表示清空全部固定汇率
 */
public record CurrencyConfigUpdateRequest(
        @Pattern(regexp = "[A-Za-z]{3}", message = "mainCurrency 须为 3 位 ISO 4217 币种代码") String mainCurrency,
        @Size(max = 200, message = "fixedRates 最多 200 条") @Valid List<FixedRateRequest> fixedRates) {

    /** 转换为应用命令。 */
    public CurrencyConfigUpdateCommand toCommand() {
        return new CurrencyConfigUpdateCommand(
                mainCurrency,
                fixedRates == null
                        ? null
                        : fixedRates.stream().map(item -> new ExchangeRateView(item.currency(), item.rate())).toList());
    }

    /**
     * 一条固定汇率。
     *
     * @param currency 币种（ISO 4217 代码，大小写不敏感）
     * @param rate     1 单位该币种可兑换的主币种金额
     */
    public record FixedRateRequest(
            @NotBlank(message = "currency 不能为空") String currency,
            @NotNull(message = "rate 不能为空")
            @DecimalMin(value = "0", inclusive = false, message = "rate 必须大于 0") BigDecimal rate) {
    }
}

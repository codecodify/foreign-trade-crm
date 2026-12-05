package com.codecodify.crm.core.modules.system.currency.adapter.web;

import com.codecodify.crm.core.modules.system.currency.adapter.web.request.CurrencyConfigUpdateRequest;
import com.codecodify.crm.core.modules.system.currency.adapter.web.response.CurrencyConfigResponse;
import com.codecodify.crm.core.modules.system.currency.application.CurrencyConfigService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 企业币种设置 HTTP 接口：主币种与固定汇率的查询与维护。 */
@RestController
@RequestMapping("/admin-api/system/currency-config")
@RequiredArgsConstructor
public class CurrencyConfigController {

    /** 企业币种设置应用服务。 */
    private final CurrencyConfigService currencyConfigService;

    /** 查询主币种与固定汇率。 */
    @GetMapping("/get")
    @PreAuthorize("@permission.hasPermission('system:currency:query')")
    public CurrencyConfigResponse get() {
        return CurrencyConfigResponse.from(currencyConfigService.getConfig());
    }

    /** 更新主币种与固定汇率：主币种只能首次设置，固定汇率传了则整体替换。 */
    @PutMapping("/update")
    @PreAuthorize("@permission.hasPermission('system:currency:update')")
    public CurrencyConfigResponse update(@Valid @RequestBody CurrencyConfigUpdateRequest request) {
        return CurrencyConfigResponse.from(currencyConfigService.updateConfig(request.toCommand()));
    }
}

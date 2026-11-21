package com.codecodify.crm.core.modules.customer.pool.adapter.web;

import com.codecodify.crm.core.modules.customer.pool.adapter.web.request.CustomerPoolConfigUpdateRequest;
import com.codecodify.crm.core.modules.customer.pool.adapter.web.response.CustomerPoolConfigResponse;
import com.codecodify.crm.core.modules.customer.pool.application.CustomerPoolConfigService;
import com.codecodify.crm.core.modules.customer.support.web.response.MutationResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 客户公海与私海额度规则配置 HTTP 接口。
 */
@RestController
@RequestMapping("/admin-api/customer/pool-config")
@RequiredArgsConstructor
public class CustomerPoolConfigController {

    private final CustomerPoolConfigService configService;

    @GetMapping("/get")
    @PreAuthorize("@permission.hasPermission('customer:pool-config:query')")
    public CustomerPoolConfigResponse getConfig() {
        return CustomerPoolConfigResponse.from(configService.getConfig());
    }

    @PutMapping("/update")
    @PreAuthorize("@permission.hasRole('BOSS') and @permission.hasPermission('customer:pool-config:update')")
    public MutationResponse updateConfig(@Valid @RequestBody CustomerPoolConfigUpdateRequest request) {
        configService.updateConfig(request.toCommand());
        return MutationResponse.OK;
    }
}

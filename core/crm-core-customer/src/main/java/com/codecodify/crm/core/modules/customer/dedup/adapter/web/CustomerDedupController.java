package com.codecodify.crm.core.modules.customer.dedup.adapter.web;

import com.codecodify.crm.core.modules.customer.dedup.adapter.web.request.CustomerDedupCheckRequest;
import com.codecodify.crm.core.modules.customer.dedup.adapter.web.response.CustomerDedupCheckResponse;
import com.codecodify.crm.core.modules.customer.dedup.application.CustomerDedupService;
import com.codecodify.crm.core.modules.system.api.sensitive.Masking;
import com.codecodify.crm.core.modules.system.api.sensitive.MaskingMode;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 客户建档前主动查重 HTTP 接口。
 */
@RestController
@RequestMapping("/admin-api/customer/dedup")
@RequiredArgsConstructor
public class CustomerDedupController {

    private final CustomerDedupService dedupService;

    /** 主动查重（返回黑名单命中、精确重复与模糊相似客户脱敏摘要，强制 ALWAYS_MASKED）。 */
    @PostMapping("/check")
    @PreAuthorize("@permission.hasPermission('customer:customer:query')")
    @Masking(MaskingMode.ALWAYS_MASKED)
    public CustomerDedupCheckResponse check(@Valid @RequestBody CustomerDedupCheckRequest request) {
        return CustomerDedupCheckResponse.from(dedupService.check(request.toQuery()));
    }
}

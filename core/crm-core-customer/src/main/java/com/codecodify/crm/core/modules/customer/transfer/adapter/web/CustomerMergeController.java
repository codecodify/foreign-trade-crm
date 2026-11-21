package com.codecodify.crm.core.modules.customer.transfer.adapter.web;

import com.codecodify.crm.core.modules.customer.support.web.response.MutationResponse;
import com.codecodify.crm.core.modules.customer.transfer.adapter.web.request.CustomerMergeRequest;
import com.codecodify.crm.core.modules.customer.transfer.application.CustomerMergeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 主管客户合并 HTTP 接口。
 */
@RestController
@RequestMapping("/admin-api/customer")
@RequiredArgsConstructor
public class CustomerMergeController {

    private final CustomerMergeService mergeService;

    @PostMapping("/merge")
    @PreAuthorize("@permission.hasPermission('customer:customer:merge')")
    public MutationResponse merge(@Valid @RequestBody CustomerMergeRequest request) {
        mergeService.mergeCustomers(request.toCommand());
        return MutationResponse.OK;
    }
}

package com.codecodify.crm.core.modules.customer.transfer.adapter.web;

import com.codecodify.crm.core.modules.customer.support.web.response.MutationResponse;
import com.codecodify.crm.core.modules.customer.transfer.adapter.web.request.CustomerTransferRequest;
import com.codecodify.crm.core.modules.customer.transfer.application.CustomerTransferService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 客户转移 HTTP 接口。
 */
@RestController
@RequestMapping("/admin-api/customer")
@RequiredArgsConstructor
public class CustomerTransferController {

    private final CustomerTransferService transferService;

    @PostMapping("/transfer")
    @PreAuthorize("@permission.hasPermission('customer:customer:transfer')")
    public MutationResponse transfer(@Valid @RequestBody CustomerTransferRequest request) {
        transferService.transferCustomers(request.toCommand());
        return MutationResponse.OK;
    }
}

package com.codecodify.crm.core.modules.customer.transfer.adapter.web;

import com.codecodify.crm.core.modules.customer.support.web.binding.CustomerHttpIds;
import com.codecodify.crm.core.modules.customer.support.web.response.MutationResponse;
import com.codecodify.crm.core.modules.customer.transfer.adapter.web.request.CustomerTeamAddRequest;
import com.codecodify.crm.core.modules.customer.transfer.adapter.web.request.CustomerTeamRemoveRequest;
import com.codecodify.crm.core.modules.customer.transfer.adapter.web.response.CustomerTeamMemberResponse;
import com.codecodify.crm.core.modules.customer.transfer.application.CustomerTeamService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 客户团队协作成员管理 HTTP 接口。
 */
@RestController
@RequestMapping("/admin-api/customer/team")
@RequiredArgsConstructor
public class CustomerTeamController {

    private final CustomerTeamService teamService;

    @GetMapping("/list")
    @PreAuthorize("@permission.hasPermission('customer:customer:query')")
    public List<CustomerTeamMemberResponse> list(
            @RequestParam(value = "customerId", required = false) String customerId) {
        long parsedCustomerId = CustomerHttpIds.parsePositive(customerId, "customerId");
        return teamService.listTeamMembers(parsedCustomerId).stream()
                .map(CustomerTeamMemberResponse::from)
                .toList();
    }

    @PostMapping("/add")
    @PreAuthorize("@permission.hasPermission('customer:customer:update')")
    public MutationResponse add(@Valid @RequestBody CustomerTeamAddRequest request) {
        teamService.addTeamMember(request.toCommand());
        return MutationResponse.OK;
    }

    @DeleteMapping("/remove")
    @PreAuthorize("@permission.hasPermission('customer:customer:update')")
    public MutationResponse remove(
            @RequestParam(value = "customerId", required = false) String customerId,
            @RequestParam(value = "userId", required = false) String userId,
            @RequestBody(required = false) CustomerTeamRemoveRequest body) {
        long resolvedCustomerId = (body != null && body.customerId() != null)
                ? body.customerId()
                : CustomerHttpIds.parsePositive(customerId, "customerId");
        long resolvedUserId = (body != null && body.userId() != null)
                ? body.userId()
                : CustomerHttpIds.parsePositive(userId, "userId");
        teamService.removeTeamMember(resolvedCustomerId, resolvedUserId);
        return MutationResponse.OK;
    }
}

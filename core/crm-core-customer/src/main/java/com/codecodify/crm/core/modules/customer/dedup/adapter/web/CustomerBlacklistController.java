package com.codecodify.crm.core.modules.customer.dedup.adapter.web;

import com.codecodify.crm.core.modules.customer.dedup.adapter.web.request.CustomerBlacklistCreateRequest;
import com.codecodify.crm.core.modules.customer.dedup.adapter.web.request.CustomerBlacklistPageRequest;
import com.codecodify.crm.core.modules.customer.dedup.adapter.web.request.CustomerBlacklistStatusRequest;
import com.codecodify.crm.core.modules.customer.dedup.adapter.web.response.CustomerBlacklistPageResponse;
import com.codecodify.crm.core.modules.customer.dedup.adapter.web.response.CustomerBlacklistResponse;
import com.codecodify.crm.core.modules.customer.dedup.application.CustomerBlacklistService;
import com.codecodify.crm.core.modules.customer.support.web.binding.CustomerHttpIds;
import com.codecodify.crm.core.modules.customer.support.web.response.IdResponse;
import com.codecodify.crm.core.modules.customer.support.web.response.MutationResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 客户建档黑名单管理 HTTP 接口。
 */
@RestController
@RequestMapping("/admin-api/customer/blacklist")
@RequiredArgsConstructor
public class CustomerBlacklistController {

    private final CustomerBlacklistService blacklistService;

    /** 新增建档黑名单条目（拒绝公共邮箱域名按域名类拉黑）。 */
    @PostMapping("/create")
    @PreAuthorize("@permission.hasPermission('customer:blacklist:create')")
    public IdResponse create(@Valid @RequestBody CustomerBlacklistCreateRequest request) {
        return IdResponse.of(blacklistService.createBlacklist(request.toCommand()));
    }

    /** 启用或停用建档黑名单条目。 */
    @PutMapping("/update-status")
    @PreAuthorize("@permission.hasPermission('customer:blacklist:update')")
    public MutationResponse updateStatus(@Valid @RequestBody CustomerBlacklistStatusRequest request) {
        return MutationResponse.of(blacklistService.updateBlacklistStatus(request.id(), request.status()));
    }

    /** 逻辑删除建档黑名单条目。 */
    @DeleteMapping("/delete")
    @PreAuthorize("@permission.hasPermission('customer:blacklist:delete')")
    public MutationResponse delete(@RequestParam("id") String id) {
        blacklistService.deleteBlacklist(CustomerHttpIds.parsePositive(id, "id"));
        return MutationResponse.OK;
    }

    /** 分页查询建档黑名单列表。 */
    @GetMapping("/page")
    @PreAuthorize("@permission.hasPermission('customer:blacklist:query')")
    public CustomerBlacklistPageResponse page(CustomerBlacklistPageRequest request) {
        var page = blacklistService.getBlacklistPage(request == null ? null : request.toQuery());
        return new CustomerBlacklistPageResponse(
                page.total(),
                page.items().stream().map(CustomerBlacklistResponse::from).toList());
    }
}

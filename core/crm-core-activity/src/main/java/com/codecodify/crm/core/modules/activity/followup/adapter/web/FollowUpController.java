package com.codecodify.crm.core.modules.activity.followup.adapter.web;

import com.codecodify.crm.core.modules.activity.followup.adapter.web.binding.FollowUpUpdateBinder;
import com.codecodify.crm.core.modules.activity.followup.adapter.web.request.FollowUpCreateRequest;
import com.codecodify.crm.core.modules.activity.followup.adapter.web.request.FollowUpPageRequest;
import com.codecodify.crm.core.modules.activity.followup.adapter.web.response.FollowUpPageResponse;
import com.codecodify.crm.core.modules.activity.followup.adapter.web.response.FollowUpResponse;
import com.codecodify.crm.core.modules.activity.followup.application.FollowUpApplicationService;
import com.codecodify.crm.core.modules.activity.support.web.binding.ActivityHttpIds;
import com.codecodify.crm.core.modules.activity.support.web.response.IdResponse;
import com.codecodify.crm.core.modules.activity.support.web.response.MutationResponse;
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
import tools.jackson.databind.JsonNode;

/**
 * 销售跟进记录管理 HTTP 接口。
 */
@RestController
@RequestMapping("/admin-api/activity/follow-up")
@RequiredArgsConstructor
public class FollowUpController {

    private final FollowUpApplicationService followUpService;
    private final FollowUpUpdateBinder updateBinder;

    @PostMapping("/create")
    @PreAuthorize("@permission.hasPermission('activity:follow-up:create')")
    public IdResponse create(@Valid @RequestBody FollowUpCreateRequest request) {
        return IdResponse.of(followUpService.createFollowUp(request.toCommand()));
    }

    @PutMapping("/update")
    @PreAuthorize("@permission.hasPermission('activity:follow-up:update')")
    public MutationResponse update(@RequestBody JsonNode request) {
        return MutationResponse.of(followUpService.updateFollowUp(updateBinder.bind(request)));
    }

    @DeleteMapping("/delete")
    @PreAuthorize("@permission.hasPermission('activity:follow-up:delete')")
    public MutationResponse delete(@RequestParam("id") String id) {
        followUpService.deleteFollowUp(ActivityHttpIds.parsePositive(id, "id"));
        return MutationResponse.OK;
    }

    @GetMapping("/get")
    @PreAuthorize("@permission.hasPermission('activity:follow-up:query')")
    public FollowUpResponse get(@RequestParam("id") String id) {
        return FollowUpResponse.from(
                followUpService.getFollowUp(ActivityHttpIds.parsePositive(id, "id")));
    }

    @GetMapping("/page")
    @PreAuthorize("@permission.hasPermission('activity:follow-up:query')")
    public FollowUpPageResponse page(FollowUpPageRequest request) {
        var page = followUpService.getFollowUpPage(
                request == null ? new FollowUpPageRequest(null, null, null, null, null, null, null, null).toQuery() : request.toQuery());
        return new FollowUpPageResponse(
                page.total(),
                page.items().stream().map(FollowUpResponse::from).toList());
    }
}

package com.codecodify.crm.core.modules.opportunity.pipeline.adapter.web;

import com.codecodify.crm.core.modules.opportunity.pipeline.adapter.web.binding.OpportunityUpdateBinder;
import com.codecodify.crm.core.modules.opportunity.pipeline.adapter.web.request.OpportunityAdvanceStageRequest;
import com.codecodify.crm.core.modules.opportunity.pipeline.adapter.web.request.OpportunityCreateRequest;
import com.codecodify.crm.core.modules.opportunity.pipeline.adapter.web.request.OpportunityPageRequest;
import com.codecodify.crm.core.modules.opportunity.pipeline.adapter.web.request.OpportunityReopenRequest;
import com.codecodify.crm.core.modules.opportunity.pipeline.adapter.web.request.OpportunityReplaceItemsRequest;
import com.codecodify.crm.core.modules.opportunity.pipeline.adapter.web.request.OpportunityTransferRequest;
import com.codecodify.crm.core.modules.opportunity.pipeline.adapter.web.response.OpportunityPageResponse;
import com.codecodify.crm.core.modules.opportunity.pipeline.adapter.web.response.OpportunityResponse;
import com.codecodify.crm.core.modules.opportunity.pipeline.application.OpportunityApplicationService;
import com.codecodify.crm.core.modules.opportunity.support.web.binding.OpportunityHttpIds;
import com.codecodify.crm.core.modules.opportunity.support.web.response.IdResponse;
import com.codecodify.crm.core.modules.opportunity.support.web.response.MutationResponse;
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
 * 外贸商机与销售漏斗管理 HTTP 接口。
 */
@RestController
@RequestMapping("/admin-api/opportunity")
@RequiredArgsConstructor
public class OpportunityController {

    private final OpportunityApplicationService opportunityService;
    private final OpportunityUpdateBinder updateBinder;

    @PostMapping("/create")
    @PreAuthorize("@permission.hasPermission('opportunity:opportunity:create')")
    public IdResponse create(@Valid @RequestBody OpportunityCreateRequest request) {
        return IdResponse.of(opportunityService.createOpportunity(request.toCommand()));
    }

    @PutMapping("/update")
    @PreAuthorize("@permission.hasPermission('opportunity:opportunity:update')")
    public MutationResponse update(@RequestBody JsonNode request) {
        return MutationResponse.of(opportunityService.updateOpportunity(updateBinder.bind(request)));
    }

    @PutMapping("/replace-items")
    @PreAuthorize("@permission.hasPermission('opportunity:opportunity:update')")
    public MutationResponse replaceItems(@Valid @RequestBody OpportunityReplaceItemsRequest request) {
        opportunityService.replaceItems(request.opportunityId(), request.toItemCommands());
        return MutationResponse.OK;
    }

    @PostMapping("/advance-stage")
    @PreAuthorize("@permission.hasPermission('opportunity:opportunity:advance-stage')")
    public MutationResponse advanceStage(@Valid @RequestBody OpportunityAdvanceStageRequest request) {
        opportunityService.advanceStage(request.toCommand());
        return MutationResponse.OK;
    }

    @PostMapping("/reopen")
    @PreAuthorize("@permission.hasPermission('opportunity:opportunity:reopen')")
    public MutationResponse reopen(@Valid @RequestBody OpportunityReopenRequest request) {
        opportunityService.reopenOpportunity(request.id());
        return MutationResponse.OK;
    }

    @PostMapping("/transfer")
    @PreAuthorize("@permission.hasPermission('opportunity:opportunity:transfer')")
    public MutationResponse transfer(@Valid @RequestBody OpportunityTransferRequest request) {
        opportunityService.transferOpportunity(request.id(), request.targetOwnerUserId());
        return MutationResponse.OK;
    }

    @DeleteMapping("/delete")
    @PreAuthorize("@permission.hasPermission('opportunity:opportunity:delete')")
    public MutationResponse delete(@RequestParam("id") String id) {
        opportunityService.deleteOpportunity(OpportunityHttpIds.parsePositive(id, "id"));
        return MutationResponse.OK;
    }

    @GetMapping("/get")
    @PreAuthorize("@permission.hasPermission('opportunity:opportunity:query')")
    public OpportunityResponse get(@RequestParam("id") String id) {
        return OpportunityResponse.from(
                opportunityService.getOpportunity(OpportunityHttpIds.parsePositive(id, "id")));
    }

    @GetMapping("/page")
    @PreAuthorize("@permission.hasPermission('opportunity:opportunity:query')")
    public OpportunityPageResponse page(OpportunityPageRequest request) {
        var page = opportunityService.getOpportunityPage(request == null ? null : request.toQuery());
        return new OpportunityPageResponse(
                page.total(),
                page.items().stream().map(OpportunityResponse::from).toList());
    }
}

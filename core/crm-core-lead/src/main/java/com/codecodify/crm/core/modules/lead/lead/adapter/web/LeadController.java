package com.codecodify.crm.core.modules.lead.lead.adapter.web;

import com.codecodify.crm.core.modules.lead.lead.adapter.web.binding.LeadUpdateBinder;
import com.codecodify.crm.core.modules.lead.lead.adapter.web.request.LeadCreateRequest;
import com.codecodify.crm.core.modules.lead.lead.adapter.web.request.LeadDisqualifyRequest;
import com.codecodify.crm.core.modules.lead.lead.adapter.web.request.LeadPageRequest;
import com.codecodify.crm.core.modules.lead.lead.adapter.web.request.LeadReopenRequest;
import com.codecodify.crm.core.modules.lead.lead.adapter.web.request.LeadTransferRequest;
import com.codecodify.crm.core.modules.lead.lead.adapter.web.request.LeadTransformRequest;
import com.codecodify.crm.core.modules.lead.lead.adapter.web.response.LeadDuplicateMatchResponse;
import com.codecodify.crm.core.modules.lead.lead.adapter.web.response.LeadPageResponse;
import com.codecodify.crm.core.modules.lead.lead.adapter.web.response.LeadResponse;
import com.codecodify.crm.core.modules.lead.lead.adapter.web.response.LeadTransformResponse;
import com.codecodify.crm.core.modules.lead.lead.application.LeadApplicationService;
import com.codecodify.crm.core.modules.lead.support.web.binding.LeadHttpIds;
import com.codecodify.crm.core.modules.lead.support.web.response.IdResponse;
import com.codecodify.crm.core.modules.lead.support.web.response.MutationResponse;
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

import java.util.List;

/**
 * 外贸线索管理与转化 HTTP 接口。
 */
@RestController
@RequestMapping("/admin-api/lead")
@RequiredArgsConstructor
public class LeadController {

    private final LeadApplicationService leadService;
    private final LeadUpdateBinder updateBinder;

    @PostMapping("/create")
    @PreAuthorize("@permission.hasPermission('lead:lead:create')")
    public IdResponse create(@Valid @RequestBody LeadCreateRequest request) {
        return IdResponse.of(leadService.createLead(request.toCommand()));
    }

    @PutMapping("/update")
    @PreAuthorize("@permission.hasPermission('lead:lead:update')")
    public MutationResponse update(@RequestBody JsonNode request) {
        return MutationResponse.of(leadService.updateLead(updateBinder.bind(request)));
    }

    @DeleteMapping("/delete")
    @PreAuthorize("@permission.hasPermission('lead:lead:delete')")
    public MutationResponse delete(@RequestParam("id") String id) {
        leadService.deleteLead(LeadHttpIds.parsePositive(id, "id"));
        return MutationResponse.OK;
    }

    @GetMapping("/get")
    @PreAuthorize("@permission.hasPermission('lead:lead:query')")
    public LeadResponse get(@RequestParam("id") String id) {
        return LeadResponse.from(
                leadService.getLead(LeadHttpIds.parsePositive(id, "id")));
    }

    @GetMapping("/page")
    @PreAuthorize("@permission.hasPermission('lead:lead:query')")
    public LeadPageResponse page(LeadPageRequest request) {
        var page = leadService.getLeadPage(request == null ? null : request.toQuery());
        return new LeadPageResponse(
                page.total(),
                page.items().stream().map(LeadResponse::from).toList());
    }

    @GetMapping("/check-duplicates")
    @PreAuthorize("@permission.hasPermission('lead:lead:query')")
    public List<LeadDuplicateMatchResponse> checkDuplicates(@RequestParam("id") String id) {
        return leadService.checkDuplicatesForLead(LeadHttpIds.parsePositive(id, "id")).stream()
                .map(LeadDuplicateMatchResponse::from)
                .toList();
    }

    @PostMapping("/transform")
    @PreAuthorize("@permission.hasPermission('lead:lead:transform')")
    public LeadTransformResponse transform(@Valid @RequestBody LeadTransformRequest request) {
        return LeadTransformResponse.from(leadService.transformLead(request.toCommand()));
    }

    @PostMapping("/disqualify")
    @PreAuthorize("@permission.hasPermission('lead:lead:disqualify')")
    public MutationResponse disqualify(@Valid @RequestBody LeadDisqualifyRequest request) {
        leadService.disqualifyLead(request.id(), request.disqualifyReason());
        return MutationResponse.OK;
    }

    @PostMapping("/reopen")
    @PreAuthorize("@permission.hasPermission('lead:lead:reopen')")
    public MutationResponse reopen(@Valid @RequestBody LeadReopenRequest request) {
        leadService.reopenLead(request.id());
        return MutationResponse.OK;
    }

    @PostMapping("/transfer")
    @PreAuthorize("@permission.hasPermission('lead:lead:transfer')")
    public MutationResponse transfer(@Valid @RequestBody LeadTransferRequest request) {
        leadService.transferLead(request.id(), request.targetOwnerUserId());
        return MutationResponse.OK;
    }
}

package com.codecodify.crm.core.modules.inquiry.webhook.adapter.web;

import com.codecodify.crm.core.modules.inquiry.support.web.binding.InquiryHttpIds;
import com.codecodify.crm.core.modules.inquiry.support.web.response.MutationResponse;
import com.codecodify.crm.core.modules.inquiry.webhook.adapter.web.request.WebhookChannelCreateRequest;
import com.codecodify.crm.core.modules.inquiry.webhook.adapter.web.request.WebhookChannelIdRequest;
import com.codecodify.crm.core.modules.inquiry.webhook.adapter.web.request.WebhookChannelToggleRequest;
import com.codecodify.crm.core.modules.inquiry.webhook.adapter.web.request.WebhookChannelUpdateRequest;
import com.codecodify.crm.core.modules.inquiry.webhook.adapter.web.response.WebhookChannelResponse;
import com.codecodify.crm.core.modules.inquiry.webhook.adapter.web.response.WebhookChannelSecretResponse;
import com.codecodify.crm.core.modules.inquiry.webhook.application.InquiryWebhookChannelService;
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

import java.util.List;

/**
 * 询盘 Webhook 接收渠道管理 HTTP 接口。
 */
@RestController
@RequestMapping("/admin-api/inquiry/webhook-channel")
@RequiredArgsConstructor
public class InquiryWebhookChannelController {

    private final InquiryWebhookChannelService channelService;

    @GetMapping("/list")
    @PreAuthorize("@permission.hasPermission('inquiry:webhook:manage')")
    public List<WebhookChannelResponse> list() {
        return channelService.listChannels().stream()
                .map(WebhookChannelResponse::from)
                .toList();
    }

    @PostMapping("/create")
    @PreAuthorize("@permission.hasPermission('inquiry:webhook:manage')")
    public WebhookChannelSecretResponse create(@Valid @RequestBody WebhookChannelCreateRequest request) {
        return WebhookChannelSecretResponse.from(channelService.createChannel(request.toCommand()));
    }

    @PutMapping("/update")
    @PreAuthorize("@permission.hasPermission('inquiry:webhook:manage')")
    public MutationResponse update(@Valid @RequestBody WebhookChannelUpdateRequest request) {
        channelService.updateChannel(request.toCommand());
        return MutationResponse.OK;
    }

    @PostMapping("/toggle")
    @PreAuthorize("@permission.hasPermission('inquiry:webhook:manage')")
    public MutationResponse toggle(@Valid @RequestBody WebhookChannelToggleRequest request) {
        channelService.toggleChannel(request.id(), request.enabled());
        return MutationResponse.OK;
    }

    @PostMapping("/rotate-secret")
    @PreAuthorize("@permission.hasPermission('inquiry:webhook:manage')")
    public WebhookChannelSecretResponse rotateSecret(@Valid @RequestBody WebhookChannelIdRequest request) {
        return WebhookChannelSecretResponse.from(channelService.rotateSecret(request.id()));
    }

    @DeleteMapping("/delete")
    @PreAuthorize("@permission.hasPermission('inquiry:webhook:manage')")
    public MutationResponse delete(@RequestParam("id") String id) {
        channelService.deleteChannel(InquiryHttpIds.parsePositive(id, "id"));
        return MutationResponse.OK;
    }
}

package com.codecodify.crm.core.modules.mail.mailbox.adapter.web;

import com.codecodify.crm.core.modules.mail.mailbox.adapter.web.request.MailMessagePageRequest;
import com.codecodify.crm.core.modules.mail.mailbox.adapter.web.request.MailSendRequest;
import com.codecodify.crm.core.modules.mail.mailbox.adapter.web.request.MailSyncRequest;
import com.codecodify.crm.core.modules.mail.mailbox.adapter.web.response.MailMessagePageResponse;
import com.codecodify.crm.core.modules.mail.mailbox.adapter.web.response.MailMessageResponse;
import com.codecodify.crm.core.modules.mail.mailbox.adapter.web.response.MailSyncResultResponse;
import com.codecodify.crm.core.modules.mail.mailbox.application.MailMessageApplicationService;
import com.codecodify.crm.core.modules.mail.support.web.binding.MailHttpIds;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 外贸业务往来邮件收发与同步 HTTP 接口。
 */
@RestController
@RequestMapping("/admin-api/mail/message")
@RequiredArgsConstructor
public class MailMessageController {

    private final MailMessageApplicationService messageService;

    @GetMapping("/page")
    @PreAuthorize("@permission.hasPermission('mail:message:query')")
    public MailMessagePageResponse page(MailMessagePageRequest request) {
        var page = messageService.pageMyMessages(request == null ? null : request.toQuery());
        return new MailMessagePageResponse(
                page.total(),
                page.list().stream().map(MailMessageResponse::from).toList());
    }

    @GetMapping("/get")
    @PreAuthorize("@permission.hasPermission('mail:message:query')")
    public MailMessageResponse get(@RequestParam("id") String id) {
        return MailMessageResponse.from(messageService.getMessage(MailHttpIds.parsePositive(id, "id")));
    }

    @GetMapping("/list-by-customer")
    @PreAuthorize("@permission.hasPermission('mail:message:query')")
    public List<MailMessageResponse> listByCustomer(@RequestParam("customerId") String customerId) {
        return messageService.listByCustomer(MailHttpIds.parsePositive(customerId, "customerId")).stream()
                .map(MailMessageResponse::from)
                .toList();
    }

    @GetMapping("/list-by-inquiry")
    @PreAuthorize("@permission.hasPermission('mail:message:query')")
    public List<MailMessageResponse> listByInquiry(@RequestParam("inquiryId") String inquiryId) {
        return messageService.listByInquiry(MailHttpIds.parsePositive(inquiryId, "inquiryId")).stream()
                .map(MailMessageResponse::from)
                .toList();
    }

    @PostMapping("/sync")
    @PreAuthorize("@permission.hasPermission('mail:message:query')")
    public MailSyncResultResponse sync(@Valid @RequestBody MailSyncRequest request) {
        return MailSyncResultResponse.from(messageService.syncAccount(request.accountId()));
    }

    @PostMapping("/send")
    @PreAuthorize("@permission.hasPermission('mail:message:send')")
    public MailMessageResponse send(@Valid @RequestBody MailSendRequest request) {
        return MailMessageResponse.from(messageService.sendSingleEmail(request.toCommand()));
    }
}

package com.codecodify.crm.core.modules.mail.mailbox.adapter.web;

import com.codecodify.crm.core.modules.mail.mailbox.adapter.web.request.MailAccountCreateRequest;
import com.codecodify.crm.core.modules.mail.mailbox.adapter.web.request.MailAccountTestRequest;
import com.codecodify.crm.core.modules.mail.mailbox.adapter.web.request.MailAccountUpdateRequest;
import com.codecodify.crm.core.modules.mail.mailbox.adapter.web.response.MailAccountResponse;
import com.codecodify.crm.core.modules.mail.mailbox.adapter.web.response.MailTestResultResponse;
import com.codecodify.crm.core.modules.mail.mailbox.application.MailAccountApplicationService;
import com.codecodify.crm.core.modules.mail.support.web.binding.MailHttpIds;
import com.codecodify.crm.core.modules.mail.support.web.response.IdResponse;
import com.codecodify.crm.core.modules.mail.support.web.response.MutationResponse;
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
 * 企业邮箱账号配置与连接测试 HTTP 接口。
 */
@RestController
@RequestMapping("/admin-api/mail/account")
@RequiredArgsConstructor
public class MailAccountController {

    private final MailAccountApplicationService accountService;

    @GetMapping("/list")
    @PreAuthorize("@permission.hasPermission('mail:account:query')")
    public List<MailAccountResponse> list() {
        return accountService.listMyAccounts().stream()
                .map(MailAccountResponse::from)
                .toList();
    }

    @PostMapping("/create")
    @PreAuthorize("@permission.hasPermission('mail:account:manage')")
    public IdResponse create(@Valid @RequestBody MailAccountCreateRequest request) {
        return IdResponse.of(accountService.createAccount(request.toCommand()));
    }

    @PutMapping("/update")
    @PreAuthorize("@permission.hasPermission('mail:account:manage')")
    public MutationResponse update(@Valid @RequestBody MailAccountUpdateRequest request) {
        accountService.updateAccount(request.toCommand());
        return MutationResponse.OK;
    }

    @PostMapping("/test")
    @PreAuthorize("@permission.hasPermission('mail:account:manage')")
    public MailTestResultResponse test(@Valid @RequestBody MailAccountTestRequest request) {
        return MailTestResultResponse.from(accountService.testConnection(request.toCommand()));
    }

    @DeleteMapping("/delete")
    @PreAuthorize("@permission.hasPermission('mail:account:manage')")
    public MutationResponse delete(@RequestParam("id") String id) {
        accountService.deleteAccount(MailHttpIds.parsePositive(id, "id"));
        return MutationResponse.OK;
    }
}

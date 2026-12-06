package com.codecodify.crm.core.modules.mail.mailbox.adapter.web.request;

import com.codecodify.crm.core.modules.mail.mailbox.application.dto.SendSingleMailCommand;
import com.codecodify.crm.core.modules.mail.support.web.binding.StrictMailIdDeserializer;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.util.List;

/**
 * 人工单封发送或回复业务邮件请求（严禁群发）。
 */
public record MailSendRequest(
        @NotNull(message = "发件邮箱账号 ID 不能为空")
        @JsonDeserialize(using = StrictMailIdDeserializer.class)
        Long accountId,
        @NotBlank(message = "收件人邮箱不能为空") String toAddress,
        List<String> ccAddresses,
        @NotBlank(message = "邮件主题不能为空") String subject,
        String bodyText,
        String bodyHtml,
        String inReplyTo,
        @JsonDeserialize(using = StrictMailIdDeserializer.class)
        Long customerId,
        @JsonDeserialize(using = StrictMailIdDeserializer.class)
        Long contactId,
        @JsonDeserialize(using = StrictMailIdDeserializer.class)
        Long inquiryId) {

    public MailSendRequest {
        ccAddresses = ccAddresses == null ? List.of() : List.copyOf(ccAddresses);
    }

    public SendSingleMailCommand toCommand() {
        return new SendSingleMailCommand(
                accountId,
                toAddress,
                ccAddresses,
                subject,
                bodyText,
                bodyHtml,
                inReplyTo,
                customerId,
                contactId,
                inquiryId);
    }
}

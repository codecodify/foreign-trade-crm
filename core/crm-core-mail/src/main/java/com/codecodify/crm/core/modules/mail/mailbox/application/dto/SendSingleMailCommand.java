package com.codecodify.crm.core.modules.mail.mailbox.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.util.List;

/**
 * 单封人工发送或回复业务邮件命令（严禁群发）。
 */
public record SendSingleMailCommand(
        long accountId,
        String toAddress,
        List<String> ccAddresses,
        String subject,
        String bodyText,
        String bodyHtml,
        String inReplyTo,
        Long customerId,
        Long contactId,
        Long inquiryId) {

    public SendSingleMailCommand {
        if (accountId <= 0L) {
            throw new InvalidParameterException("accountId 必须大于 0");
        }
        ccAddresses = ccAddresses == null ? List.of() : List.copyOf(ccAddresses);
    }
}

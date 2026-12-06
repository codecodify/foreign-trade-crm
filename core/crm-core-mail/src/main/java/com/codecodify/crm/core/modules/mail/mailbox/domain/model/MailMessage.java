package com.codecodify.crm.core.modules.mail.mailbox.domain.model;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.time.Instant;
import java.util.List;

/**
 * 业务往来邮件领域模型（支持 IMAP 收件同步与 SMTP 单封去信记录）。
 */
public record MailMessage(
        Long id,
        long accountId,
        long ownerUserId,
        MailDirection direction,
        Long messageUid,
        String rfcMessageId,
        String inReplyTo,
        String subject,
        String fromAddress,
        String fromName,
        String toAddresses,
        String ccAddresses,
        String bodyText,
        String bodyHtml,
        Instant sentAt,
        Long customerId,
        Long contactId,
        Long inquiryId,
        boolean readFlag,
        Instant createTime) {

    public static MailMessage createOutbound(
            long accountId,
            long ownerUserId,
            String rfcMessageId,
            String inReplyTo,
            String subject,
            String fromAddress,
            String fromName,
            String toAddress,
            List<String> ccList,
            String bodyText,
            String sanitizedBodyHtml,
            Instant sentAt,
            Long customerId,
            Long contactId,
            Long inquiryId) {
        validateAccountAndOwner(accountId, ownerUserId, sentAt);
        String safeSubject = MailAddressPolicy.normalizeSubject(subject);
        String safeTo = MailAddressPolicy.normalizeSingleRecipient(toAddress);
        List<String> safeCc = MailAddressPolicy.normalizeCcRecipients(ccList, safeTo);
        String safeInReplyTo = MailAddressPolicy.normalizeOptionalHeaderText(inReplyTo, "inReplyTo", 255);
        return new MailMessage(
                null,
                accountId,
                ownerUserId,
                MailDirection.OUTBOUND,
                null,
                MailAddressPolicy.normalizeOptionalHeaderText(rfcMessageId, "rfcMessageId", 255),
                safeInReplyTo,
                safeSubject,
                MailAddressPolicy.normalizeAccountEmail(fromAddress),
                MailAddressPolicy.normalizeOptionalHeaderText(fromName, "fromName", 255),
                safeTo,
                safeCc.isEmpty() ? null : String.join(",", safeCc),
                bodyText,
                sanitizedBodyHtml,
                sentAt,
                customerId,
                contactId,
                inquiryId,
                true,
                sentAt);
    }

    public static MailMessage createInbound(
            long accountId,
            long ownerUserId,
            Long messageUid,
            String rfcMessageId,
            String inReplyTo,
            String subject,
            String fromAddress,
            String fromName,
            String toAddresses,
            String ccAddresses,
            String bodyText,
            String sanitizedBodyHtml,
            Instant sentAt,
            Long customerId,
            Long contactId) {
        validateAccountAndOwner(accountId, ownerUserId, sentAt);
        String normalizedSubject = (subject == null || subject.isBlank()) ? "（无主题）" : subject.trim();
        if (normalizedSubject.length() > MailAddressPolicy.MAX_SUBJECT_LENGTH) {
            normalizedSubject = normalizedSubject.substring(0, MailAddressPolicy.MAX_SUBJECT_LENGTH);
        }
        String normalizedFrom = (fromAddress == null || fromAddress.isBlank())
                ? "unknown@invalid.local"
                : fromAddress.trim().toLowerCase();
        String normalizedTo = (toAddresses == null || toAddresses.isBlank()) ? "" : truncate(toAddresses.trim(), 1000);
        return new MailMessage(
                null,
                accountId,
                ownerUserId,
                MailDirection.INBOUND,
                messageUid,
                truncate(rfcMessageId, 255),
                truncate(inReplyTo, 255),
                normalizedSubject,
                truncate(normalizedFrom, 255),
                truncate(fromName, 255),
                normalizedTo,
                truncate(ccAddresses, 1000),
                bodyText,
                sanitizedBodyHtml,
                sentAt,
                customerId,
                contactId,
                null,
                false,
                sentAt);
    }

    private static void validateAccountAndOwner(long accountId, long ownerUserId, Instant sentAt) {
        if (accountId <= 0L) {
            throw new InvalidParameterException("accountId 必须大于 0");
        }
        if (ownerUserId <= 0L) {
            throw new InvalidParameterException("ownerUserId 必须大于 0");
        }
        if (sentAt == null) {
            throw new InvalidParameterException("sentAt 不能为空");
        }
    }

    private static String truncate(String raw, int maxLen) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        return trimmed.length() > maxLen ? trimmed.substring(0, maxLen) : trimmed;
    }
}

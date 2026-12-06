package com.codecodify.crm.core.modules.mail.mailbox.infrastructure.transport;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.mail.MailErrorCodes;
import com.codecodify.crm.core.modules.mail.mailbox.application.dto.IncomingMailPayload;
import com.codecodify.crm.core.modules.mail.mailbox.application.dto.MailSentReceipt;
import com.codecodify.crm.core.modules.mail.mailbox.application.dto.MailServerSpec;
import com.codecodify.crm.core.modules.mail.mailbox.application.dto.MailTestResultView;
import com.codecodify.crm.core.modules.mail.mailbox.application.dto.OutgoingMailPayload;
import com.codecodify.crm.core.modules.mail.mailbox.application.port.MailTransportPort;
import jakarta.mail.Address;
import jakarta.mail.BodyPart;
import jakarta.mail.Folder;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.Multipart;
import jakarta.mail.Part;
import jakarta.mail.Session;
import jakarta.mail.Store;
import jakarta.mail.Transport;
import jakarta.mail.UIDFolder;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeBodyPart;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;
import jakarta.mail.internet.MimeUtility;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Properties;

/**
 * 基于 Jakarta Mail (Angus Mail) 的 SMTP 单封发信与 IMAP 增量收取适配器。
 */
@Component
@RequiredArgsConstructor
public class JakartaMailTransportAdapter implements MailTransportPort {

    private static final Logger LOG = System.getLogger(JakartaMailTransportAdapter.class.getName());
    private static final int CONNECT_TIMEOUT_MS = 10_000;
    private static final int IO_TIMEOUT_MS = 15_000;
    private static final int MAX_BODY_CHARS = 500_000;

    private final Clock clock;

    @Override
    public MailTestResultView testConnection(MailServerSpec server) {
        boolean smtpOk = false;
        boolean imapOk = false;
        StringBuilder details = new StringBuilder();

        Session smtpSession = Session.getInstance(buildSmtpProperties(server));
        try (Transport transport = smtpSession.getTransport("smtp")) {
            transport.connect(server.smtpHost(), server.smtpPort(), server.username(), server.password());
            smtpOk = true;
        } catch (MessagingException ex) {
            details.append("SMTP 连接失败：").append(safeReason(ex));
        }

        String imapProtocol = server.imapSsl() ? "imaps" : "imap";
        Session imapSession = Session.getInstance(buildImapProperties(server, imapProtocol));
        try (Store store = imapSession.getStore(imapProtocol)) {
            store.connect(server.imapHost(), server.imapPort(), server.username(), server.password());
            try (Folder inbox = store.getFolder("INBOX")) {
                inbox.open(Folder.READ_ONLY);
                imapOk = true;
            }
        } catch (MessagingException ex) {
            if (!details.isEmpty()) {
                details.append("；");
            }
            details.append("IMAP 连接失败：").append(safeReason(ex));
        }

        String message = (smtpOk && imapOk) ? "SMTP 与 IMAP 服务器连接验证成功" : details.toString();
        return new MailTestResultView(smtpOk, imapOk, message);
    }

    @Override
    public MailSentReceipt sendSingleEmail(MailServerSpec server, OutgoingMailPayload payload) {
        Session smtpSession = Session.getInstance(buildSmtpProperties(server));
        Instant sentAt = clock.instant();
        try {
            MimeMessage message = new MimeMessage(smtpSession);
            message.setFrom(new InternetAddress(server.emailAddress(), server.displayName(), "UTF-8"));
            message.setRecipient(Message.RecipientType.TO, new InternetAddress(payload.toAddress()));
            if (!payload.ccAddresses().isEmpty()) {
                InternetAddress[] cc = new InternetAddress[payload.ccAddresses().size()];
                for (int i = 0; i < payload.ccAddresses().size(); i++) {
                    cc[i] = new InternetAddress(payload.ccAddresses().get(i));
                }
                message.setRecipients(Message.RecipientType.CC, cc);
            }
            message.setSubject(payload.subject(), "UTF-8");
            message.setSentDate(Date.from(sentAt));
            if (payload.inReplyTo() != null && !payload.inReplyTo().isBlank()) {
                message.setHeader("In-Reply-To", payload.inReplyTo());
                message.setHeader("References", payload.inReplyTo());
            }

            if (payload.bodyHtml() != null && !payload.bodyHtml().isBlank()) {
                var multipart = new MimeMultipart("alternative");
                if (payload.bodyText() != null && !payload.bodyText().isBlank()) {
                    var textPart = new MimeBodyPart();
                    textPart.setText(payload.bodyText(), "UTF-8");
                    multipart.addBodyPart(textPart);
                }
                var htmlPart = new MimeBodyPart();
                htmlPart.setContent(payload.bodyHtml(), "text/html; charset=UTF-8");
                multipart.addBodyPart(htmlPart);
                message.setContent(multipart);
            } else {
                message.setText(payload.bodyText() == null ? "" : payload.bodyText(), "UTF-8");
            }
            message.saveChanges();

            try (Transport transport = smtpSession.getTransport("smtp")) {
                transport.connect(server.smtpHost(), server.smtpPort(), server.username(), server.password());
                transport.sendMessage(message, message.getAllRecipients());
            }
            String messageId = stripBrackets(message.getMessageID());
            return new MailSentReceipt(messageId, sentAt);
        } catch (MessagingException | UnsupportedEncodingException | RuntimeException ex) {
            LOG.log(Level.WARNING, "SMTP 发送邮件失败（host=" + server.smtpHost() + "）：" + ex.getMessage());
            throw new BusinessException(MailErrorCodes.MAIL_SEND_FAILED);
        }
    }

    @Override
    public List<IncomingMailPayload> fetchNewMessages(MailServerSpec server, long sinceUid, int maxFetch) {
        String protocol = server.imapSsl() ? "imaps" : "imap";
        Session session = Session.getInstance(buildImapProperties(server, protocol));
        int effectiveLimit = maxFetch <= 0 ? 50 : maxFetch;

        try (Store store = session.getStore(protocol)) {
            store.connect(server.imapHost(), server.imapPort(), server.username(), server.password());
            try (Folder inbox = store.getFolder("INBOX")) {
                inbox.open(Folder.READ_ONLY);
                if (!(inbox instanceof UIDFolder uidFolder)) {
                    throw new IllegalStateException("IMAP 邮箱文件夹不支持 UIDFolder 增量拉取");
                }
                if (inbox.getMessageCount() == 0) {
                    return List.of();
                }
                Message[] rawMessages = uidFolder.getMessagesByUID(Math.max(1L, sinceUid + 1L), UIDFolder.LASTUID);
                if (rawMessages == null || rawMessages.length == 0) {
                    return List.of();
                }

                List<UidMessagePair> pairs = new ArrayList<>(rawMessages.length);
                for (Message msg : rawMessages) {
                    if (msg == null) {
                        continue;
                    }
                    long uid = uidFolder.getUID(msg);
                    if (uid > sinceUid) {
                        pairs.add(new UidMessagePair(uid, msg));
                    }
                }
                if (pairs.isEmpty()) {
                    return List.of();
                }

                pairs.sort(Comparator.comparingLong(UidMessagePair::uid));
                // 首次全量拉取遇到历史超大邮箱时仅截取最近窗口，避免一次拉取阻塞
                int startIdx = (sinceUid == 0L && pairs.size() > effectiveLimit)
                        ? pairs.size() - effectiveLimit
                        : 0;
                int endIdx = Math.min(pairs.size(), startIdx + effectiveLimit);

                List<IncomingMailPayload> results = new ArrayList<>(endIdx - startIdx);
                for (int i = startIdx; i < endIdx; i++) {
                    UidMessagePair entry = pairs.get(i);
                    results.add(readIncomingMessage(entry.uid(), entry.message()));
                }
                return List.copyOf(results);
            }
        } catch (MessagingException | IOException ex) {
            LOG.log(Level.WARNING, "IMAP 同步邮件失败（host=" + server.imapHost() + "）：" + ex.getMessage());
            throw new BusinessException(MailErrorCodes.MAIL_CONNECTION_FAILED);
        }
    }

    private IncomingMailPayload readIncomingMessage(long uid, Message message)
            throws MessagingException, IOException {
        String[] msgIdHeaders = message.getHeader("Message-ID");
        String rfcMessageId = (msgIdHeaders != null && msgIdHeaders.length > 0)
                ? stripBrackets(msgIdHeaders[0])
                : null;
        String[] inReplyToHeaders = message.getHeader("In-Reply-To");
        String inReplyTo = (inReplyToHeaders != null && inReplyToHeaders.length > 0)
                ? stripBrackets(inReplyToHeaders[0])
                : null;

        String subject = decodeTextQuietly(message.getSubject());
        Address[] fromAddresses = message.getFrom();
        String fromAddress = "";
        String fromName = null;
        if (fromAddresses != null && fromAddresses.length > 0) {
            if (fromAddresses[0] instanceof InternetAddress inet) {
                fromAddress = inet.getAddress() == null ? "" : inet.getAddress();
                fromName = decodeTextQuietly(inet.getPersonal());
            } else {
                fromAddress = fromAddresses[0].toString();
            }
        }

        String toAddresses = joinAddresses(message.getRecipients(Message.RecipientType.TO));
        String ccAddresses = joinAddresses(message.getRecipients(Message.RecipientType.CC));

        Date rawDate = message.getSentDate() != null ? message.getSentDate() : message.getReceivedDate();
        Instant sentAt = rawDate == null ? clock.instant() : rawDate.toInstant();

        BodyAccumulator body = new BodyAccumulator();
        extractPartContent(message, body);

        return new IncomingMailPayload(
                uid,
                rfcMessageId,
                inReplyTo,
                subject,
                fromAddress,
                fromName,
                toAddresses,
                ccAddresses,
                truncateBody(body.plainText.toString()),
                truncateBody(body.htmlText.toString()),
                sentAt);
    }

    private static void extractPartContent(Part part, BodyAccumulator acc)
            throws MessagingException, IOException {
        if (part.isMimeType("text/plain") && !isAttachment(part)) {
            if (part.getContent() instanceof String text) {
                appendLimited(acc.plainText, text);
            }
            return;
        }
        if (part.isMimeType("text/html") && !isAttachment(part)) {
            if (part.getContent() instanceof String html) {
                appendLimited(acc.htmlText, html);
            }
            return;
        }
        if (part.isMimeType("multipart/*") && part.getContent() instanceof Multipart multipart) {
            int count = multipart.getCount();
            for (int i = 0; i < count; i++) {
                BodyPart bodyPart = multipart.getBodyPart(i);
                extractPartContent(bodyPart, acc);
            }
        }
    }

    private static boolean isAttachment(Part part) throws MessagingException {
        String disposition = part.getDisposition();
        return disposition != null && Part.ATTACHMENT.equalsIgnoreCase(disposition);
    }

    private static void appendLimited(StringBuilder builder, String content) {
        if (content == null || content.isEmpty() || builder.length() >= MAX_BODY_CHARS) {
            return;
        }
        int remaining = MAX_BODY_CHARS - builder.length();
        if (!builder.isEmpty()) {
            builder.append('\n');
            remaining--;
        }
        if (remaining > 0) {
            builder.append(content.length() > remaining ? content.substring(0, remaining) : content);
        }
    }

    private static String truncateBody(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        return text.length() > MAX_BODY_CHARS ? text.substring(0, MAX_BODY_CHARS) : text;
    }

    private static String joinAddresses(Address[] addresses) {
        if (addresses == null || addresses.length == 0) {
            return null;
        }
        List<String> list = new ArrayList<>(addresses.length);
        for (Address addr : addresses) {
            if (addr instanceof InternetAddress inet && inet.getAddress() != null) {
                list.add(inet.getAddress().trim().toLowerCase());
            } else if (addr != null) {
                list.add(addr.toString().trim());
            }
        }
        return list.isEmpty() ? null : String.join(",", list);
    }

    private static Properties buildSmtpProperties(MailServerSpec server) {
        var props = new Properties();
        props.put("mail.transport.protocol", "smtp");
        props.put("mail.smtp.host", server.smtpHost());
        props.put("mail.smtp.port", Integer.toString(server.smtpPort()));
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.connectiontimeout", Integer.toString(CONNECT_TIMEOUT_MS));
        props.put("mail.smtp.timeout", Integer.toString(IO_TIMEOUT_MS));
        props.put("mail.smtp.writetimeout", Integer.toString(IO_TIMEOUT_MS));
        if (server.smtpSsl()) {
            props.put("mail.smtp.ssl.enable", "true");
            props.put("mail.smtp.ssl.checkserveridentity", "true");
        } else {
            props.put("mail.smtp.starttls.enable", "true");
        }
        return props;
    }

    private static Properties buildImapProperties(MailServerSpec server, String protocol) {
        var props = new Properties();
        props.put("mail.store.protocol", protocol);
        props.put("mail." + protocol + ".host", server.imapHost());
        props.put("mail." + protocol + ".port", Integer.toString(server.imapPort()));
        props.put("mail." + protocol + ".connectiontimeout", Integer.toString(CONNECT_TIMEOUT_MS));
        props.put("mail." + protocol + ".timeout", Integer.toString(IO_TIMEOUT_MS));
        if (server.imapSsl()) {
            props.put("mail." + protocol + ".ssl.enable", "true");
            props.put("mail." + protocol + ".ssl.checkserveridentity", "true");
        } else {
            props.put("mail.imap.starttls.enable", "true");
        }
        return props;
    }

    private static String stripBrackets(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.startsWith("<") && trimmed.endsWith(">") && trimmed.length() > 2) {
            trimmed = trimmed.substring(1, trimmed.length() - 1);
        }
        return trimmed.length() > 255 ? trimmed.substring(0, 255) : trimmed;
    }

    private static String decodeTextQuietly(String raw) {
        if (raw == null) {
            return null;
        }
        try {
            return MimeUtility.decodeText(raw);
        } catch (UnsupportedEncodingException _) {
            return raw;
        }
    }

    private static String safeReason(Throwable ex) {
        String msg = ex.getMessage();
        return (msg == null || msg.isBlank()) ? ex.getClass().getSimpleName() : msg;
    }

    private record UidMessagePair(long uid, Message message) {
    }

    private static final class BodyAccumulator {
        private final StringBuilder plainText = new StringBuilder();
        private final StringBuilder htmlText = new StringBuilder();
    }
}

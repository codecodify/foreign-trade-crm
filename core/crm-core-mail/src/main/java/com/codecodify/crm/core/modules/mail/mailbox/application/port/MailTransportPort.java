package com.codecodify.crm.core.modules.mail.mailbox.application.port;

import com.codecodify.crm.core.modules.mail.mailbox.application.dto.IncomingMailPayload;
import com.codecodify.crm.core.modules.mail.mailbox.application.dto.MailSentReceipt;
import com.codecodify.crm.core.modules.mail.mailbox.application.dto.MailServerSpec;
import com.codecodify.crm.core.modules.mail.mailbox.application.dto.MailTestResultView;
import com.codecodify.crm.core.modules.mail.mailbox.application.dto.OutgoingMailPayload;

import java.util.List;

/**
 * SMTP 单封发送与 IMAP 增量收取传输端口。
 */
public interface MailTransportPort {

    MailTestResultView testConnection(MailServerSpec server);

    MailSentReceipt sendSingleEmail(MailServerSpec server, OutgoingMailPayload payload);

    List<IncomingMailPayload> fetchNewMessages(MailServerSpec server, long sinceUid, int maxFetch);
}

package com.codecodify.crm.core.modules.inquiry.webhook.application.port;

import com.codecodify.crm.core.modules.inquiry.webhook.application.dto.WebhookChannelView;

import java.util.List;
import java.util.Optional;

/**
 * 询盘 Webhook 渠道只读查询端口。
 */
public interface InquiryWebhookChannelQueryPort {

    List<WebhookChannelView> listAll();

    Optional<WebhookChannelView> getChannel(long id);
}

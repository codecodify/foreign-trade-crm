package com.codecodify.crm.core.modules.inquiry.webhook.adapter.web;

import com.codecodify.crm.core.modules.inquiry.webhook.adapter.web.response.WebhookIngestResponse;
import com.codecodify.crm.core.modules.inquiry.webhook.application.InquiryWebhookIngestService;
import jakarta.annotation.security.PermitAll;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/**
 * 外贸独立站 / 外部表单匿名 Webhook 询盘接入公开入口：
 * 通过 {@link PermitAll} 声明为方法级匿名接口，安全依赖时间戳防重放与 HMAC-SHA256 签名验签保障。
 */
@RestController
@RequiredArgsConstructor
public class PublicInquiryWebhookController {

    private final InquiryWebhookIngestService ingestService;

    @PostMapping("/public-api/inquiry/webhook")
    @PermitAll
    public WebhookIngestResponse receive(
            @RequestHeader(value = "X-Webhook-Key", required = false) String channelKey,
            @RequestHeader(value = "X-Webhook-Timestamp", required = false) String timestamp,
            @RequestHeader(value = "X-Webhook-Signature", required = false) String signature,
            @RequestBody(required = false) String rawBody,
            HttpServletRequest request) {
        String clientIp = request == null ? null : request.getRemoteAddr();
        return WebhookIngestResponse.from(
                ingestService.ingest(channelKey, timestamp, signature, rawBody, clientIp));
    }
}

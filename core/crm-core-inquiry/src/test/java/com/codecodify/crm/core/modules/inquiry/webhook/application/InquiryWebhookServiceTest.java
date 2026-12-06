package com.codecodify.crm.core.modules.inquiry.webhook.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.inquiry.InquiryErrorCodes;
import com.codecodify.crm.core.modules.inquiry.inbox.application.InquiryApplicationService;
import com.codecodify.crm.core.modules.inquiry.inbox.application.dto.InquiryCreateCommand;
import com.codecodify.crm.core.modules.inquiry.support.audit.InquiryAuditOperatorResolver;
import com.codecodify.crm.core.modules.inquiry.support.transaction.InquiryWriteTransactions;
import com.codecodify.crm.core.modules.inquiry.webhook.application.dto.WebhookIngestResultView;
import com.codecodify.crm.core.modules.inquiry.webhook.application.dto.WebhookSecretView;
import com.codecodify.crm.core.modules.inquiry.webhook.application.port.InquiryWebhookChannelQueryPort;
import com.codecodify.crm.core.modules.inquiry.webhook.domain.model.InquiryWebhookChannel;
import com.codecodify.crm.core.modules.inquiry.webhook.domain.repository.InquiryWebhookChannelRepository;
import com.codecodify.crm.core.modules.product.api.ProductApi;
import com.codecodify.crm.core.modules.system.api.datapermission.DataPermissionApi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link InquiryWebhookIngestService} 与 {@link InquiryWebhookChannelService} 签名验签、防重放、限流与密钥轮换单元测试。
 */
class InquiryWebhookServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-06T10:00:00Z");

    private final InquiryWebhookChannelRepository channelRepository = mock(InquiryWebhookChannelRepository.class);
    private final InquiryWebhookChannelQueryPort channelQueries = mock(InquiryWebhookChannelQueryPort.class);
    private final ProductApi productApi = mock(ProductApi.class);
    private final InquiryApplicationService inquiryApplicationService = mock(InquiryApplicationService.class);
    private final DataPermissionApi dataPermissionApi = mock(DataPermissionApi.class);
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    private InquiryWebhookChannelService channelService;
    private InquiryWebhookIngestService ingestService;

    @BeforeEach
    void setUp() {
        PlatformTransactionManager tm = mock(PlatformTransactionManager.class);
        when(tm.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        var writeTransactions = new InquiryWriteTransactions(tm);
        InquiryAuditOperatorResolver operatorResolver = () -> 1L;

        when(dataPermissionApi.callWithSystemBypass(anySet(), any())).thenAnswer(inv -> {
            Supplier<?> supplier = inv.getArgument(1);
            return supplier.get();
        });

        var signatureVerifier = new WebhookSignatureVerifier(clock);
        var rateLimiter = new WebhookRateLimiter(clock);
        channelService = new InquiryWebhookChannelService(
                channelRepository, channelQueries, productApi, operatorResolver, writeTransactions, clock);
        ingestService = new InquiryWebhookIngestService(
                channelRepository, signatureVerifier, rateLimiter, inquiryApplicationService, dataPermissionApi);
    }

    @Test
    void validSignedWebhookCreatesInquiryUnderSystemBypassWithDefaultCategoryFallback() {
        String secret = "test-secret-0123456789abcdef";
        var channel = InquiryWebhookChannel.reconstitute(
                10L, "独立站主表单", "site-contact", secret, "WEBSITE_FORM", 88L, 60, true, null);
        when(channelRepository.findByChannelKey("site-contact")).thenReturn(Optional.of(channel));
        when(inquiryApplicationService.createInquiry(any())).thenReturn(5001L);

        String body = """
                {
                  "subject": "Need 500pcs 10kWh LiFePO4 battery",
                  "content": "Please quote CIF Hamburg with lead time.",
                  "companyName": "Nordic Solar GmbH",
                  "contactName": "Lars Weber",
                  "email": "lars@nordicsolar.de",
                  "countryCode": "DE",
                  "expectedQuantity": 500
                }
                """;
        String timestamp = Long.toString(NOW.getEpochSecond());
        String sigHex = WebhookSignatureVerifier.computeHmacSha256Hex(secret, timestamp + "." + body);

        WebhookIngestResultView result = ingestService.ingest(
                "site-contact", timestamp, "sha256=" + sigHex, body, "203.0.113.10");

        assertThat(result.inquiryId()).isEqualTo(5001L);
        assertThat(result.channelKey()).isEqualTo("site-contact");

        verify(dataPermissionApi).callWithSystemBypass(eq(Set.of("inquiry", "customer", "product")), any());
        ArgumentCaptor<InquiryCreateCommand> cmdCaptor = ArgumentCaptor.forClass(InquiryCreateCommand.class);
        verify(inquiryApplicationService).createInquiry(cmdCaptor.capture());
        assertThat(cmdCaptor.getValue().source()).isEqualTo("WEBSITE_FORM");
        assertThat(cmdCaptor.getValue().productCategoryId()).isEqualTo(88L);
        assertThat(cmdCaptor.getValue().expectedQuantity()).isEqualTo(500);
        assertThat(cmdCaptor.getValue().ownerUserId()).isNull();
    }

    @Test
    void wrongSignatureReturns401WebhookSignatureInvalid() {
        var channel = InquiryWebhookChannel.reconstitute(
                10L, "独立站主表单", "site-contact", "correct-secret", "WEBSITE_FORM", null, 60, true, null);
        when(channelRepository.findByChannelKey("site-contact")).thenReturn(Optional.of(channel));

        String body = "{\"subject\":\"Hi\",\"content\":\"Quote please\"}";
        String timestamp = Long.toString(NOW.getEpochSecond());
        String wrongSig = WebhookSignatureVerifier.computeHmacSha256Hex("wrong-secret", timestamp + "." + body);

        assertThatThrownBy(() -> ingestService.ingest("site-contact", timestamp, wrongSig, body, "203.0.113.11"))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> {
                    var error = ((BusinessException) ex).getErrorCode();
                    assertThat(error).isEqualTo(InquiryErrorCodes.WEBHOOK_SIGNATURE_INVALID);
                    assertThat(error.httpStatus()).isEqualTo(401);
                });
    }

    @Test
    void expiredTimestampReturns401WebhookTimestampExpired() {
        String secret = "secret-ts";
        var channel = InquiryWebhookChannel.reconstitute(
                10L, "独立站主表单", "site-ts", secret, "WEBSITE_FORM", null, 60, true, null);
        when(channelRepository.findByChannelKey("site-ts")).thenReturn(Optional.of(channel));

        String body = "{\"subject\":\"Hi\",\"content\":\"Quote please\"}";
        String staleTs = Long.toString(NOW.getEpochSecond() - 301L);
        String sig = WebhookSignatureVerifier.computeHmacSha256Hex(secret, staleTs + "." + body);

        assertThatThrownBy(() -> ingestService.ingest("site-ts", staleTs, sig, body, "203.0.113.12"))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> {
                    var error = ((BusinessException) ex).getErrorCode();
                    assertThat(error).isEqualTo(InquiryErrorCodes.WEBHOOK_TIMESTAMP_EXPIRED);
                    assertThat(error.httpStatus()).isEqualTo(401);
                });
    }

    @Test
    void disabledChannelReturns403WebhookChannelDisabled() {
        var channel = InquiryWebhookChannel.reconstitute(
                10L, "独立站主表单", "site-off", "secret-off", "WEBSITE_FORM", null, 60, false, null);
        when(channelRepository.findByChannelKey("site-off")).thenReturn(Optional.of(channel));

        String body = "{\"subject\":\"Hi\",\"content\":\"Quote please\"}";
        String ts = Long.toString(NOW.getEpochSecond());
        String sig = WebhookSignatureVerifier.computeHmacSha256Hex("secret-off", ts + "." + body);

        assertThatThrownBy(() -> ingestService.ingest("site-off", ts, sig, body, "203.0.113.13"))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> {
                    var error = ((BusinessException) ex).getErrorCode();
                    assertThat(error).isEqualTo(InquiryErrorCodes.WEBHOOK_CHANNEL_DISABLED);
                    assertThat(error.httpStatus()).isEqualTo(403);
                });
    }

    @Test
    void rateLimitExceededFromSameIpReturns429() {
        String secret = "secret-rate";
        var channel = InquiryWebhookChannel.reconstitute(
                11L, "高并发表单", "site-rate", secret, "PLATFORM", null, 2, true, null);
        when(channelRepository.findByChannelKey("site-rate")).thenReturn(Optional.of(channel));
        when(inquiryApplicationService.createInquiry(any())).thenReturn(6001L, 6002L, 6003L);

        String body = "{\"subject\":\"Need samples\",\"content\":\"Send quotation please\"}";
        String ts = Long.toString(NOW.getEpochSecond());
        String sig = WebhookSignatureVerifier.computeHmacSha256Hex(secret, ts + "." + body);

        ingestService.ingest("site-rate", ts, sig, body, "198.51.100.7");
        ingestService.ingest("site-rate", ts, sig, body, "198.51.100.7");

        assertThatThrownBy(() -> ingestService.ingest("site-rate", ts, sig, body, "198.51.100.7"))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> {
                    var error = ((BusinessException) ex).getErrorCode();
                    assertThat(error).isEqualTo(InquiryErrorCodes.WEBHOOK_RATE_LIMIT_EXCEEDED);
                    assertThat(error.httpStatus()).isEqualTo(429);
                });

        // 不同 IP 不受同一 IP 计数影响
        WebhookIngestResultView otherIpResult = ingestService.ingest("site-rate", ts, sig, body, "198.51.100.8");
        assertThat(otherIpResult.inquiryId()).isEqualTo(6003L);
    }

    @Test
    void rotateSecretInvalidatesOldSecretAndAcceptsNewSecret() {
        String oldSecret = "old-secret-value-0001";
        var channel = InquiryWebhookChannel.reconstitute(
                12L, "产品站", "site-rotate", oldSecret, "WEBSITE_FORM", null, 60, true, null);
        when(channelRepository.lockById(12L)).thenReturn(Optional.of(channel));
        when(channelRepository.update(any(), anyLong(), any())).thenReturn(true);
        when(channelRepository.findByChannelKey("site-rotate")).thenReturn(Optional.of(channel));
        when(inquiryApplicationService.createInquiry(any())).thenReturn(7001L);

        WebhookSecretView rotated = channelService.rotateSecret(12L);
        assertThat(rotated.signingSecret()).hasSize(64).isNotEqualTo(oldSecret);

        String body = "{\"subject\":\"Rotate test\",\"content\":\"Check new signature\"}";
        String ts = Long.toString(NOW.getEpochSecond());
        String oldSig = WebhookSignatureVerifier.computeHmacSha256Hex(oldSecret, ts + "." + body);
        String newSig = WebhookSignatureVerifier.computeHmacSha256Hex(rotated.signingSecret(), ts + "." + body);

        assertThatThrownBy(() -> ingestService.ingest("site-rotate", ts, oldSig, body, "203.0.113.20"))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                        .isEqualTo(InquiryErrorCodes.WEBHOOK_SIGNATURE_INVALID));

        WebhookIngestResultView ok = ingestService.ingest("site-rotate", ts, newSig, body, "203.0.113.20");
        assertThat(ok.inquiryId()).isEqualTo(7001L);
    }
}

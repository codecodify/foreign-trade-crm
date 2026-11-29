package com.codecodify.crm.core.modules.inquiry.domain;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.inquiry.InquiryErrorCodes;
import com.codecodify.crm.core.modules.inquiry.api.dto.InquiryGrade;
import com.codecodify.crm.core.modules.inquiry.inbox.domain.model.Inquiry;
import com.codecodify.crm.core.modules.inquiry.inbox.domain.model.InquiryAssignment;
import com.codecodify.crm.core.modules.inquiry.inbox.domain.model.InquirySenderProfile;
import com.codecodify.crm.core.modules.inquiry.inbox.domain.model.InquirySource;
import com.codecodify.crm.core.modules.inquiry.inbox.domain.model.InquiryStatus;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * {@link Inquiry}、{@link InquiryAssignment} 与 {@link InquirySenderProfile} 领域模型单元测试。
 */
class InquiryDomainAndClassifierTest {

    @Test
    void inquiryStateMachineEnforcesSlaReplyConvertUnlinkAndIgnoreRules() {
        Instant now = Instant.parse("2026-11-29T08:00:00Z");
        InquirySenderProfile sender = new InquirySenderProfile(
                "SolarTech Iberia S.L.", "Carlos Ruiz", "Carlos@SolarTech.es",
                "+34 911223344", null, "https://solartech.es", "es");
        assertThat(sender.email()).isEqualTo("carlos@solartech.es");
        assertThat(sender.countryCode()).isEqualTo("ES");

        // 1. 疑似垃圾询盘且未分配负责人 -> 停留在已分级（CLASSIFIED = 1）
        Inquiry spamInquiry = Inquiry.create(
                InquirySource.EMAIL,
                "Best SEO Service for your website",
                "We offer cheap backlink and seo service",
                sender,
                null,
                null,
                null,
                InquiryGrade.SPAM,
                "命中垃圾关键词",
                InquiryAssignment.unassigned());
        assertThat(spamInquiry.status()).isEqualTo(InquiryStatus.CLASSIFIED);

        // 人工将 SPAM 分级改为 B 类有效询盘 -> 自动进入待分配抢单池（PENDING_ASSIGN = 2）
        spamInquiry.reclassify(InquiryGrade.B, "人工复核为有效客户咨询");
        assertThat(spamInquiry.status()).isEqualTo(InquiryStatus.PENDING_ASSIGN);

        // 2. 已分配负责人的询盘自动计算 24 小时首次回复 SLA 截止时刻
        Inquiry assignedInquiry = Inquiry.create(
                InquirySource.WEBSITE_FORM,
                "RFQ for 550W Solar Panels",
                "Please quote 1500 pcs FOB Shanghai",
                sender,
                1001L,
                2001L,
                1500,
                InquiryGrade.A,
                "高意向询盘",
                InquiryAssignment.assigned(10L, 100L, "PRODUCT_LINE", now));
        assertThat(assignedInquiry.status()).isEqualTo(InquiryStatus.ASSIGNED);
        assertThat(assignedInquiry.slaDeadlineTime()).isEqualTo(now.plus(Duration.ofHours(24)));

        // 3. 登记首次回复 -> 状态跃迁为已回复（REPLIED = 4），禁止重复登记首次回复
        Instant replyAt = now.plus(Duration.ofHours(2));
        assignedInquiry.recordFirstReply(replyAt);
        assertThat(assignedInquiry.status()).isEqualTo(InquiryStatus.REPLIED);
        assertThat(assignedInquiry.firstReplyAt()).isEqualTo(replyAt);

        assertThatThrownBy(() -> assignedInquiry.recordFirstReply(replyAt.plusSeconds(60)))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode().code())
                .isEqualTo(InquiryErrorCodes.INQUIRY_ALREADY_REPLIED.code());

        // 4. 一键转线索 -> 状态锁定为已转化（CONVERTED = 5），禁止重复转化
        Instant convertAt = now.plus(Duration.ofHours(3));
        assignedInquiry.markConvertedToLead(5001L, convertAt);
        assertThat(assignedInquiry.status()).isEqualTo(InquiryStatus.CONVERTED);
        assertThat(assignedInquiry.leadId()).isEqualTo(5001L);

        assertThatThrownBy(() -> assignedInquiry.markLinkedToCustomer(6001L, convertAt))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode().code())
                .isEqualTo(InquiryErrorCodes.INQUIRY_ALREADY_CONVERTED.code());

        // 5. 主管解除转化关联 -> 因已有 firstReplyAt，自动回退到已回复（REPLIED = 4）
        assignedInquiry.unlinkConversion();
        assertThat(assignedInquiry.status()).isEqualTo(InquiryStatus.REPLIED);
        assertThat(assignedInquiry.leadId()).isNull();
    }
}

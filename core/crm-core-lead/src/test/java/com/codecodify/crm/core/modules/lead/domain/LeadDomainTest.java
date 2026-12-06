package com.codecodify.crm.core.modules.lead.domain;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.lead.LeadErrorCodes;
import com.codecodify.crm.core.modules.lead.lead.domain.model.Lead;
import com.codecodify.crm.core.modules.lead.lead.domain.model.LeadContactProfile;
import com.codecodify.crm.core.modules.lead.lead.domain.model.LeadStatus;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * {@link Lead}、{@link LeadContactProfile} 与 {@link com.codecodify.crm.core.modules.lead.lead.domain.model.LeadLifecycleState} 领域模型单元测试。
 */
class LeadDomainTest {

    @Test
    void leadTransitionsFromUnfollowedToFollowingAndLocksAfterTransform() {
        LeadContactProfile profile = new LeadContactProfile(
                "Hans Muller", "Procurement Director", "Hans.Muller@NordicSolar.dk",
                "+45 20112233", null, "https://nordicsolar.dk", "dk");
        assertThat(profile.email()).isEqualTo("hans.muller@nordicsolar.dk");
        assertThat(profile.countryCode()).isEqualTo("DK");
        assertThat(profile.hasAnyContactInfo()).isTrue();

        Lead lead = Lead.create(
                "Nordic Solar ApS", profile, "EXHIBITION", "550W 双玻光伏板 2000 件",
                10L, 100L, null, "慕尼黑展会名片");
        assertThat(lead.status()).isEqualTo(LeadStatus.UNFOLLOWED);

        // 写首条跟进记录 -> 状态由未跟进自动流转为跟进中
        Instant t1 = Instant.parse("2026-11-29T09:00:00Z");
        Instant next1 = Instant.parse("2026-12-02T09:00:00Z");
        lead.recordFollowUp(t1, next1);
        assertThat(lead.status()).isEqualTo(LeadStatus.FOLLOWING);
        assertThat(lead.contactLastTime()).isEqualTo(t1);
        assertThat(lead.contactNextTime()).isEqualTo(next1);

        // 标记无效必须提供原因
        assertThatThrownBy(() -> lead.markDisqualified("  "))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode().code())
                .isEqualTo(LeadErrorCodes.LEAD_DISQUALIFY_REASON_REQUIRED.code());

        lead.markDisqualified("同行套价，无真实采购需求");
        assertThat(lead.status()).isEqualTo(LeadStatus.INVALID);
        assertThat(lead.disqualifyReason()).isEqualTo("同行套价，无真实采购需求");

        // 无效状态下禁止直接转客户
        Instant t2 = Instant.parse("2026-11-29T10:00:00Z");
        assertThatThrownBy(() -> lead.markTransformed(8001L, t2))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode().code())
                .isEqualTo(LeadErrorCodes.LEAD_INVALID_CANNOT_OPERATE.code());

        // 主管恢复：因已有 contactLastTime，自动恢复为跟进中（FOLLOWING）
        lead.reopen();
        assertThat(lead.status()).isEqualTo(LeadStatus.FOLLOWING);
        assertThat(lead.disqualifyReason()).isNull();

        // 一键转客户 -> 锁定为已转化（TRANSFORMED），禁止二次转化或删除
        lead.markTransformed(8001L, t2);
        assertThat(lead.status()).isEqualTo(LeadStatus.TRANSFORMED);
        assertThat(lead.customerId()).isEqualTo(8001L);
        assertThat(lead.transformTime()).isEqualTo(t2);

        assertThatThrownBy(() -> lead.markTransformed(8002L, t2))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode().code())
                .isEqualTo(LeadErrorCodes.LEAD_ALREADY_TRANSFORMED.code());

        assertThatThrownBy(() -> lead.status().assertDeletable())
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode().code())
                .isEqualTo(LeadErrorCodes.LEAD_ALREADY_TRANSFORMED.code());
    }
}

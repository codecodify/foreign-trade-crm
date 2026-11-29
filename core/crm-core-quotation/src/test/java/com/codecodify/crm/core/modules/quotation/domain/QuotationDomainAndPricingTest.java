package com.codecodify.crm.core.modules.quotation.domain;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.quotation.QuotationErrorCodes;
import com.codecodify.crm.core.modules.quotation.quote.domain.model.Quotation;
import com.codecodify.crm.core.modules.quotation.quote.domain.model.QuotationItem;
import com.codecodify.crm.core.modules.quotation.quote.domain.model.QuotationItems;
import com.codecodify.crm.core.modules.quotation.quote.domain.model.QuotationStatus;
import com.codecodify.crm.core.modules.quotation.quote.domain.model.QuotationTermsAndPricing;
import com.codecodify.crm.core.modules.quotation.quote.domain.model.TradeIncoterm;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * {@link Quotation}、{@link QuotationTermsAndPricing} 与 {@link QuotationItems} 领域模型单元测试。
 */
class QuotationDomainAndPricingTest {

    @Test
    void quotationEnforcesApprovalFlowWhenBelowFloorPriceAndLocksAfterApprovalOrPiConversion() {
        Instant now = Instant.parse("2026-11-29T10:00:00Z");
        QuotationItems items = QuotationItems.of(List.of(
                QuotationItem.of(1001L, "SP-550W", "550W 组件", "PCS", 100,
                        new BigDecimal("66.00"), new BigDecimal("58.00"), false, true, "特批底价以下")));
        assertThat(items.itemsTotalAmount()).isEqualByComparingTo("5800.0000");
        assertThat(items.hasAnyBelowFloorPrice()).isTrue();

        QuotationTermsAndPricing terms = new QuotationTermsAndPricing(
                "usd", new BigDecimal("1.000000"), TradeIncoterm.CIF,
                LocalDate.of(2026, 12, 29), new BigDecimal("0.00"),
                new BigDecimal("200.00"), new BigDecimal("50.00"),
                items.itemsTotalAmount(), new BigDecimal("6050.00"), true);

        Quotation quote = Quotation.createDraft(
                "qt-2026-001", 500L, 600L, 700L, terms, 10L, 100L, "30% T/T deposit");
        assertThat(quote.quoteNo()).isEqualTo("QT-2026-001");
        assertThat(quote.status()).isEqualTo(QuotationStatus.DRAFT);

        // 1. 提交触发底价红线（approvalRequired = true）的报价单 -> 自动进入待审批（PENDING_APPROVAL = 1）
        QuotationStatus afterSubmit = quote.submit(10L, now);
        assertThat(afterSubmit).isEqualTo(QuotationStatus.PENDING_APPROVAL);

        // 待审批状态尚未批准，禁止直接发送或转 PI
        assertThatThrownBy(() -> quote.markSent(now.plusSeconds(60)))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode().code())
                .isEqualTo(QuotationErrorCodes.QUOTATION_NOT_APPROVED_CANNOT_SEND_OR_CONFIRM.code());

        assertThatThrownBy(() -> quote.convertToPi(null, now.plusSeconds(60)))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode().code())
                .isEqualTo(QuotationErrorCodes.QUOTATION_CANNOT_CONVERT_PI.code());

        // 2. 主管驳回必须提供原因
        assertThatThrownBy(() -> quote.reject(20L, " ", now.plusSeconds(60)))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode().code())
                .isEqualTo(QuotationErrorCodes.QUOTATION_REJECT_REASON_REQUIRED.code());

        quote.reject(20L, "单价低于底价过多，请至少上调至 60 USD", now.plusSeconds(60));
        assertThat(quote.status()).isEqualTo(QuotationStatus.REJECTED);

        // 3. 业务员修改已驳回的报价单后自动回到草稿（DRAFT = 0），再次提交并由主管审批通过
        quote.updateDraftOrRejected(600L, 700L, terms, "客户承诺后续追加 500 件");
        assertThat(quote.status()).isEqualTo(QuotationStatus.DRAFT);
        quote.submit(10L, now.plusSeconds(120));
        quote.approve(20L, now.plusSeconds(180));
        assertThat(quote.status()).isEqualTo(QuotationStatus.APPROVED);

        // 审批通过后锁定，禁止直接修改（必须先 withdraw 撤回至草稿）
        assertThatThrownBy(() -> quote.updateDraftOrRejected(600L, 700L, terms, "尝试偷改价格"))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode().code())
                .isEqualTo(QuotationErrorCodes.QUOTATION_NOT_EDITABLE.code());

        // 4. 发送 -> 客户确认 -> 一键生成形式发票 PI（CONVERTED_PI = 6）
        quote.markSent(now.plusSeconds(240));
        assertThat(quote.status()).isEqualTo(QuotationStatus.SENT);
        quote.markConfirmed(now.plusSeconds(300));
        assertThat(quote.status()).isEqualTo(QuotationStatus.CONFIRMED);
        String piNo = quote.convertToPi(null, now.plusSeconds(360));
        assertThat(piNo).isEqualTo("PI-QT-2026-001");
        assertThat(quote.status()).isEqualTo(QuotationStatus.CONVERTED_PI);
    }
}

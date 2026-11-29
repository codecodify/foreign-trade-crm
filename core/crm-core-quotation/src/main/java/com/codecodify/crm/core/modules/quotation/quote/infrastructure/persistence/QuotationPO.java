package com.codecodify.crm.core.modules.quotation.quote.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.codecodify.crm.core.modules.quotation.quote.application.dto.QuotationView;
import com.codecodify.crm.core.modules.quotation.quote.domain.model.Quotation;
import com.codecodify.crm.core.modules.quotation.quote.domain.model.QuotationStatus;
import com.codecodify.crm.core.modules.quotation.quote.domain.model.QuotationTermsAndPricing;
import com.codecodify.crm.core.modules.quotation.quote.domain.model.TradeIncoterm;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * 外贸报价单与形式发票（PI）持久化对象，对应 {@code crm_quotation} 表。
 * 内聚承担与领域聚合 {@link Quotation} 及只读视图 {@link QuotationView} 的转换职责。
 */
@Getter
@Setter
@NoArgsConstructor
@TableName("crm_quotation")
public class QuotationPO {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    private String quoteNo;

    private Long customerId;

    private Long opportunityId;

    private Long contactId;

    private String currency;

    private BigDecimal exchangeRate;

    private String incoterm;

    private LocalDate validUntil;

    private BigDecimal discountPercent;

    private BigDecimal freightAmount;

    private BigDecimal insuranceAmount;

    private BigDecimal itemsTotalAmount;

    private BigDecimal totalAmount;

    private Integer approvalRequired;

    private Integer status;

    private String rejectReason;

    private Long approverUserId;

    private Instant approveTime;

    private Instant sentTime;

    private Instant confirmTime;

    private String piNo;

    private Instant piTime;

    private Long ownerUserId;

    private Long deptId;

    private String remark;

    private Long creator;

    private Instant createTime;

    private Long updater;

    private Instant updateTime;

    @TableField("deleted_millis")
    @TableLogic(value = "0", delval = "ROUND(UNIX_TIMESTAMP(UTC_TIMESTAMP(3)) * 1000)")
    private Long deletedMillis;

    static QuotationPO fromNew(Quotation quotation, long operator, Instant now) {
        var po = new QuotationPO();
        po.setQuoteNo(quotation.quoteNo());
        po.setCustomerId(quotation.customerId());
        po.setOpportunityId(quotation.opportunityId());
        po.setContactId(quotation.contactId());
        po.setCurrency(quotation.currency());
        po.setExchangeRate(quotation.exchangeRate());
        po.setIncoterm(quotation.incoterm().name());
        po.setValidUntil(quotation.validUntil());
        po.setDiscountPercent(quotation.discountPercent());
        po.setFreightAmount(quotation.freightAmount());
        po.setInsuranceAmount(quotation.insuranceAmount());
        po.setItemsTotalAmount(quotation.itemsTotalAmount());
        po.setTotalAmount(quotation.totalAmount());
        po.setApprovalRequired(quotation.approvalRequired() ? 1 : 0);
        po.setStatus(quotation.status().code());
        po.setRejectReason(quotation.rejectReason());
        po.setApproverUserId(quotation.approverUserId());
        po.setApproveTime(quotation.approveTime());
        po.setSentTime(quotation.sentTime());
        po.setConfirmTime(quotation.confirmTime());
        po.setPiNo(quotation.piNo());
        po.setPiTime(quotation.piTime());
        po.setOwnerUserId(quotation.ownerUserId());
        po.setDeptId(quotation.deptId());
        po.setRemark(quotation.remark());
        po.setCreator(operator);
        po.setCreateTime(now);
        po.setUpdater(operator);
        po.setUpdateTime(now);
        po.setDeletedMillis(0L);
        return po;
    }

    Quotation toDomain() {
        QuotationTermsAndPricing termsAndPricing = new QuotationTermsAndPricing(
                currency,
                exchangeRate,
                TradeIncoterm.fromCodeOrDefault(incoterm),
                validUntil,
                discountPercent,
                freightAmount,
                insuranceAmount,
                itemsTotalAmount,
                totalAmount,
                approvalRequired != null && approvalRequired == 1);
        return Quotation.restore(
                id,
                quoteNo,
                customerId,
                opportunityId,
                contactId,
                termsAndPricing,
                QuotationStatus.fromCodeOrDefault(status),
                rejectReason,
                approverUserId,
                approveTime,
                sentTime,
                confirmTime,
                piNo,
                piTime,
                ownerUserId,
                deptId,
                remark);
    }

    QuotationView toView() {
        return new QuotationView(
                id,
                quoteNo,
                customerId,
                null,
                opportunityId,
                contactId,
                currency,
                QuotationTermsAndPricing.scaleExchangeRate(exchangeRate),
                incoterm == null ? TradeIncoterm.FOB.name() : incoterm,
                validUntil,
                QuotationTermsAndPricing.scalePercent(discountPercent),
                QuotationTermsAndPricing.scaleMoney(freightAmount),
                QuotationTermsAndPricing.scaleMoney(insuranceAmount),
                QuotationTermsAndPricing.scaleMoney(itemsTotalAmount),
                QuotationTermsAndPricing.scaleMoney(totalAmount),
                approvalRequired != null && approvalRequired == 1,
                status == null ? QuotationStatus.DRAFT.code() : status,
                rejectReason,
                approverUserId,
                approveTime,
                sentTime,
                confirmTime,
                piNo,
                piTime,
                ownerUserId,
                null,
                deptId,
                remark,
                List.of(),
                createTime);
    }
}

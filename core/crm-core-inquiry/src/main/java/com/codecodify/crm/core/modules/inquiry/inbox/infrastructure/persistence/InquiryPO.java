package com.codecodify.crm.core.modules.inquiry.inbox.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.codecodify.crm.core.modules.inquiry.api.dto.InquiryGrade;
import com.codecodify.crm.core.modules.inquiry.inbox.application.dto.InquiryView;
import com.codecodify.crm.core.modules.inquiry.inbox.domain.model.Inquiry;
import com.codecodify.crm.core.modules.inquiry.inbox.domain.model.InquiryAssignment;
import com.codecodify.crm.core.modules.inquiry.inbox.domain.model.InquiryConversion;
import com.codecodify.crm.core.modules.inquiry.inbox.domain.model.InquirySenderProfile;
import com.codecodify.crm.core.modules.inquiry.inbox.domain.model.InquirySource;
import com.codecodify.crm.core.modules.inquiry.inbox.domain.model.InquiryStatus;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * 外贸询盘持久化对象，对应 {@code crm_inquiry} 表。
 * 负责与领域对象 {@link Inquiry} 及只读视图 {@link InquiryView} 之间的相互转换。
 */
@Getter
@Setter
@NoArgsConstructor
@TableName("crm_inquiry")
public class InquiryPO {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    private String source;

    private String subject;

    private String content;

    private String companyName;

    private String contactName;

    private String email;

    private String mobile;

    private String whatsapp;

    private String website;

    private String countryCode;

    private Long productId;

    private Long productCategoryId;

    private Integer expectedQuantity;

    private String grade;

    private String gradeReason;

    private Integer status;

    private Long ownerUserId;

    private Long deptId;

    private String assignRule;

    private Instant assignTime;

    private Instant slaDeadlineTime;

    private Instant firstReplyAt;

    private Long leadId;

    private Long customerId;

    private Instant convertTime;

    private String ignoreReason;

    private Long creator;

    private Instant createTime;

    private Long updater;

    private Instant updateTime;

    @TableField("deleted_millis")
    @TableLogic(value = "0", delval = "ROUND(UNIX_TIMESTAMP(UTC_TIMESTAMP(3)) * 1000)")
    private Long deletedMillis;

    static InquiryPO fromNew(Inquiry inquiry, long operator, Instant now) {
        var po = new InquiryPO();
        po.setSource(inquiry.source().name());
        po.setSubject(inquiry.subject());
        po.setContent(inquiry.content());
        po.setCompanyName(inquiry.companyName());
        po.setContactName(inquiry.contactName());
        po.setEmail(inquiry.email());
        po.setMobile(inquiry.mobile());
        po.setWhatsapp(inquiry.whatsapp());
        po.setWebsite(inquiry.website());
        po.setCountryCode(inquiry.countryCode());
        po.setProductId(inquiry.productId());
        po.setProductCategoryId(inquiry.productCategoryId());
        po.setExpectedQuantity(inquiry.expectedQuantity());
        po.setGrade(inquiry.grade().name());
        po.setGradeReason(inquiry.gradeReason());
        po.setStatus(inquiry.status().code());
        po.setOwnerUserId(inquiry.ownerUserId());
        po.setDeptId(inquiry.deptId());
        po.setAssignRule(inquiry.assignRule());
        po.setAssignTime(inquiry.assignTime());
        po.setSlaDeadlineTime(inquiry.slaDeadlineTime());
        po.setFirstReplyAt(inquiry.firstReplyAt());
        po.setLeadId(inquiry.leadId());
        po.setCustomerId(inquiry.customerId());
        po.setConvertTime(inquiry.convertTime());
        po.setIgnoreReason(inquiry.ignoreReason());
        po.setCreator(operator);
        po.setCreateTime(now);
        po.setUpdater(operator);
        po.setUpdateTime(now);
        po.setDeletedMillis(0L);
        return po;
    }

    Inquiry toDomain() {
        InquirySenderProfile senderProfile = new InquirySenderProfile(
                companyName,
                contactName,
                email,
                mobile,
                whatsapp,
                website,
                countryCode);
        InquiryAssignment assignment = new InquiryAssignment(
                ownerUserId,
                deptId,
                assignRule,
                assignTime,
                slaDeadlineTime,
                firstReplyAt);
        InquiryConversion conversion = new InquiryConversion(
                leadId,
                customerId,
                convertTime);
        return Inquiry.restore(
                id,
                InquirySource.fromCodeOrDefault(source),
                subject,
                content,
                senderProfile,
                productId,
                productCategoryId,
                expectedQuantity,
                grade == null ? InquiryGrade.B : InquiryGrade.fromCode(grade),
                gradeReason,
                InquiryStatus.fromCodeOrDefault(status),
                assignment,
                conversion,
                ignoreReason);
    }

    InquiryView toView() {
        return new InquiryView(
                id,
                source,
                subject,
                content,
                companyName,
                contactName,
                email,
                mobile,
                whatsapp,
                website,
                countryCode,
                productId,
                productCategoryId,
                expectedQuantity,
                grade == null ? InquiryGrade.B.name() : grade,
                gradeReason,
                status == null ? InquiryStatus.CLASSIFIED.code() : status,
                ownerUserId,
                null,
                deptId,
                assignRule,
                assignTime,
                slaDeadlineTime,
                firstReplyAt,
                leadId,
                customerId,
                convertTime,
                ignoreReason,
                createTime);
    }
}

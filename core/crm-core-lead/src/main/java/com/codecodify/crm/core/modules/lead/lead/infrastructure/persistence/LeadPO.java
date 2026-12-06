package com.codecodify.crm.core.modules.lead.lead.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.codecodify.crm.core.modules.lead.lead.application.dto.LeadView;
import com.codecodify.crm.core.modules.lead.lead.domain.model.Lead;
import com.codecodify.crm.core.modules.lead.lead.domain.model.LeadContactProfile;
import com.codecodify.crm.core.modules.lead.lead.domain.model.LeadLifecycleState;
import com.codecodify.crm.core.modules.lead.lead.domain.model.LeadStatus;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * 外贸线索持久化对象，对应 {@code crm_lead} 表。
 * 负责与领域对象 {@link Lead} 及只读视图 {@link LeadView} 之间的相互转换。
 */
@Getter
@Setter
@NoArgsConstructor
@TableName("crm_lead")
public class LeadPO {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    private String name;

    private String contactName;

    private String contactTitle;

    private String email;

    private String mobile;

    private String whatsapp;

    private String website;

    private String countryCode;

    private String source;

    private String productIntent;

    private Integer status;

    private String disqualifyReason;

    private Long customerId;

    private Instant transformTime;

    private Long ownerUserId;

    private Long deptId;

    private Instant contactLastTime;

    private Instant contactNextTime;

    private String remark;

    private Long creator;

    private Instant createTime;

    private Long updater;

    private Instant updateTime;

    @TableField("deleted_millis")
    @TableLogic(value = "0", delval = "ROUND(UNIX_TIMESTAMP(UTC_TIMESTAMP(3)) * 1000)")
    private Long deletedMillis;

    static LeadPO fromNew(Lead lead, long operator, Instant now) {
        var po = new LeadPO();
        po.setName(lead.name());
        po.setContactName(lead.contactName());
        po.setContactTitle(lead.contactTitle());
        po.setEmail(lead.email());
        po.setMobile(lead.mobile());
        po.setWhatsapp(lead.whatsapp());
        po.setWebsite(lead.website());
        po.setCountryCode(lead.countryCode());
        po.setSource(lead.source());
        po.setProductIntent(lead.productIntent());
        po.setStatus(lead.status().code());
        po.setDisqualifyReason(lead.disqualifyReason());
        po.setCustomerId(lead.customerId());
        po.setTransformTime(lead.transformTime());
        po.setOwnerUserId(lead.ownerUserId());
        po.setDeptId(lead.deptId());
        po.setContactLastTime(lead.contactLastTime());
        po.setContactNextTime(lead.contactNextTime());
        po.setRemark(lead.remark());
        po.setCreator(operator);
        po.setCreateTime(now);
        po.setUpdater(operator);
        po.setUpdateTime(now);
        po.setDeletedMillis(0L);
        return po;
    }

    Lead toDomain() {
        LeadContactProfile contactProfile = new LeadContactProfile(
                contactName,
                contactTitle,
                email,
                mobile,
                whatsapp,
                website,
                countryCode);
        LeadLifecycleState lifecycle = new LeadLifecycleState(
                LeadStatus.fromCodeOrDefault(status),
                disqualifyReason,
                customerId,
                transformTime,
                contactLastTime,
                contactNextTime);
        return Lead.restore(
                id,
                name,
                contactProfile,
                source,
                productIntent,
                lifecycle,
                ownerUserId,
                deptId,
                remark);
    }

    LeadView toView() {
        return new LeadView(
                id,
                name,
                contactName,
                contactTitle,
                email,
                mobile,
                whatsapp,
                website,
                countryCode,
                source,
                productIntent,
                status == null ? LeadStatus.UNFOLLOWED.code() : status,
                disqualifyReason,
                customerId,
                transformTime,
                ownerUserId,
                null,
                deptId,
                contactLastTime,
                contactNextTime,
                remark,
                createTime);
    }
}

package com.codecodify.crm.core.modules.customer.profile.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.codecodify.crm.core.modules.customer.profile.application.dto.ContactView;
import com.codecodify.crm.core.modules.customer.profile.domain.model.Contact;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/**
 * 客户联系人表持久化对象，对应 crm_contact 表。
 * 内聚承担与领域聚合 {@link Contact} 及只读视图 {@link ContactView} 的双向映射职责。
 */
@Getter
@Setter
@TableName("crm_contact")
public class ContactPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long customerId;
    private String name;
    private String title;
    private String email;
    private String normalizedEmail;
    private String emailDomain;
    private String mobile;
    private String normalizedMobile;
    private String whatsapp;
    private String normalizedWhatsapp;
    private Boolean primaryContact;
    private String remark;
    private Long creator;
    private Instant createTime;
    private Long updater;
    private Instant updateTime;
    @TableLogic
    private Long deletedMillis = 0L;

    static ContactPO fromNew(Contact contact, long operator, Instant now) {
        var row = new ContactPO();
        row.customerId = contact.customerId();
        row.name = contact.name();
        row.title = contact.title();
        row.email = contact.email();
        row.normalizedEmail = contact.normalizedEmail();
        row.emailDomain = contact.emailDomain();
        row.mobile = contact.mobile();
        row.normalizedMobile = contact.normalizedMobile();
        row.whatsapp = contact.whatsapp();
        row.normalizedWhatsapp = contact.normalizedWhatsapp();
        row.primaryContact = contact.primaryContact();
        row.remark = contact.remark();
        row.creator = operator;
        row.createTime = now;
        row.updater = operator;
        row.updateTime = now;
        return row;
    }

    Contact toDomain() {
        return Contact.restore(
                id,
                customerId,
                name,
                title,
                email,
                normalizedEmail,
                emailDomain,
                mobile,
                normalizedMobile,
                whatsapp,
                normalizedWhatsapp,
                Boolean.TRUE.equals(primaryContact),
                remark);
    }

    ContactView toView() {
        return new ContactView(
                id,
                customerId,
                name,
                title,
                email,
                mobile,
                whatsapp,
                Boolean.TRUE.equals(primaryContact),
                remark,
                createTime);
    }
}

package com.codecodify.crm.core.modules.customer.profile.domain.model;

import com.codecodify.crm.core.common.change.FieldChange;
import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/**
 * 客户联系人领域聚合根，纯 Java 实现并通过 {@link Change} 记录当次变更字段。
 * 每次更新 email、mobile、whatsapp 时同步计算规范化值与企业邮箱域名。
 */
public final class Contact {

    public enum Change {
        NAME,
        TITLE,
        EMAIL,
        MOBILE,
        WHATSAPP,
        PRIMARY_CONTACT,
        REMARK
    }

    private static final int MAX_NAME_LENGTH = 64;
    private static final int MAX_TITLE_LENGTH = 64;
    private static final int MAX_EMAIL_LENGTH = 128;
    private static final int MAX_PHONE_LENGTH = 32;
    private static final int MAX_REMARK_LENGTH = 500;

    private final Long id;
    private final long customerId;
    private String name;
    private String title;
    private String email;
    private String normalizedEmail;
    private String emailDomain;
    private String mobile;
    private String normalizedMobile;
    private String whatsapp;
    private String normalizedWhatsapp;
    private boolean primaryContact;
    private String remark;
    private final EnumSet<Change> changes = EnumSet.noneOf(Change.class);

    private Contact(
            Long id,
            long customerId,
            String name,
            String title,
            String email,
            String normalizedEmail,
            String emailDomain,
            String mobile,
            String normalizedMobile,
            String whatsapp,
            String normalizedWhatsapp,
            boolean primaryContact,
            String remark) {
        this.id = id;
        this.customerId = customerId;
        this.name = name;
        this.title = title;
        this.email = email;
        this.normalizedEmail = normalizedEmail;
        this.emailDomain = emailDomain;
        this.mobile = mobile;
        this.normalizedMobile = normalizedMobile;
        this.whatsapp = whatsapp;
        this.normalizedWhatsapp = normalizedWhatsapp;
        this.primaryContact = primaryContact;
        this.remark = remark;
    }

    /** 构造新建的客户联系人聚合。 */
    public static Contact create(
            long customerId,
            String name,
            String title,
            String email,
            String mobile,
            String whatsapp,
            boolean primaryContact,
            String remark) {
        if (customerId <= 0) {
            throw new InvalidParameterException("customerId 必须大于 0");
        }
        String validName = requireValidName(name);
        String validTitle = normalizeOptionalText(title, MAX_TITLE_LENGTH, "title");
        String validEmail = normalizeOptionalText(email, MAX_EMAIL_LENGTH, "email");
        String normEmail = CustomerNormalizer.normalizeEmail(validEmail);
        String enterpriseDomain = CustomerNormalizer.extractEnterpriseEmailDomain(validEmail);
        String validMobile = normalizeOptionalText(mobile, MAX_PHONE_LENGTH, "mobile");
        String normMobile = CustomerNormalizer.normalizePhone(validMobile);
        String validWhatsapp = normalizeOptionalText(whatsapp, MAX_PHONE_LENGTH, "whatsapp");
        String normWhatsapp = CustomerNormalizer.normalizePhone(validWhatsapp);
        String validRemark = normalizeOptionalRemark(remark);

        return new Contact(
                null,
                customerId,
                validName,
                validTitle,
                validEmail,
                normEmail,
                enterpriseDomain,
                validMobile,
                normMobile,
                validWhatsapp,
                normWhatsapp,
                primaryContact,
                validRemark
        );
    }

    /** 从持久化行恢复联系人聚合根。 */
    public static Contact restore(
            long id,
            long customerId,
            String name,
            String title,
            String email,
            String normalizedEmail,
            String emailDomain,
            String mobile,
            String normalizedMobile,
            String whatsapp,
            String normalizedWhatsapp,
            boolean primaryContact,
            String remark) {
        if (id <= 0) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        if (customerId <= 0) {
            throw new InvalidParameterException("customerId 必须大于 0");
        }
        return new Contact(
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
                primaryContact,
                remark
        );
    }

    /** 按局部更新字段修改联系人资料，联系方式变化时同步重算规范化字段。 */
    public void updateProfile(
            FieldChange<String> nameChange,
            FieldChange<String> titleChange,
            FieldChange<String> emailChange,
            FieldChange<String> mobileChange,
            FieldChange<String> whatsappChange,
            FieldChange<String> remarkChange) {
        nameChange.ifSupplied(this::rename);
        titleChange.ifSupplied(this::changeTitle);
        emailChange.ifSupplied(this::changeEmail);
        mobileChange.ifSupplied(this::changeMobile);
        whatsappChange.ifSupplied(this::changeWhatsapp);
        remarkChange.ifSupplied(this::changeRemark);
    }

    public void rename(String newName) {
        String validName = requireValidName(newName);
        if (!Objects.equals(this.name, validName)) {
            this.name = validName;
            this.changes.add(Change.NAME);
        }
    }

    public void changeTitle(String newTitle) {
        String validTitle = normalizeOptionalText(newTitle, MAX_TITLE_LENGTH, "title");
        if (!Objects.equals(this.title, validTitle)) {
            this.title = validTitle;
            this.changes.add(Change.TITLE);
        }
    }

    public void changeEmail(String newEmail) {
        String validEmail = normalizeOptionalText(newEmail, MAX_EMAIL_LENGTH, "email");
        String normEmail = CustomerNormalizer.normalizeEmail(validEmail);
        String enterpriseDomain = CustomerNormalizer.extractEnterpriseEmailDomain(validEmail);
        if (!Objects.equals(this.email, validEmail)
                || !Objects.equals(this.normalizedEmail, normEmail)
                || !Objects.equals(this.emailDomain, enterpriseDomain)) {
            this.email = validEmail;
            this.normalizedEmail = normEmail;
            this.emailDomain = enterpriseDomain;
            this.changes.add(Change.EMAIL);
        }
    }

    public void changeMobile(String newMobile) {
        String validMobile = normalizeOptionalText(newMobile, MAX_PHONE_LENGTH, "mobile");
        String normMobile = CustomerNormalizer.normalizePhone(validMobile);
        if (!Objects.equals(this.mobile, validMobile)
                || !Objects.equals(this.normalizedMobile, normMobile)) {
            this.mobile = validMobile;
            this.normalizedMobile = normMobile;
            this.changes.add(Change.MOBILE);
        }
    }

    public void changeWhatsapp(String newWhatsapp) {
        String validWhatsapp = normalizeOptionalText(newWhatsapp, MAX_PHONE_LENGTH, "whatsapp");
        String normWhatsapp = CustomerNormalizer.normalizePhone(validWhatsapp);
        if (!Objects.equals(this.whatsapp, validWhatsapp)
                || !Objects.equals(this.normalizedWhatsapp, normWhatsapp)) {
            this.whatsapp = validWhatsapp;
            this.normalizedWhatsapp = normWhatsapp;
            this.changes.add(Change.WHATSAPP);
        }
    }

    public void markPrimary(boolean primary) {
        if (this.primaryContact != primary) {
            this.primaryContact = primary;
            this.changes.add(Change.PRIMARY_CONTACT);
        }
    }

    public void changeRemark(String newRemark) {
        String validRemark = normalizeOptionalRemark(newRemark);
        if (!Objects.equals(this.remark, validRemark)) {
            this.remark = validRemark;
            this.changes.add(Change.REMARK);
        }
    }

    public Long id() {
        return id;
    }

    public long persistedId() {
        if (id == null) {
            throw new IllegalStateException("未持久化联系人尚未分配 ID");
        }
        return id;
    }

    public long customerId() {
        return customerId;
    }

    public String name() {
        return name;
    }

    public String title() {
        return title;
    }

    public String email() {
        return email;
    }

    public String normalizedEmail() {
        return normalizedEmail;
    }

    public String emailDomain() {
        return emailDomain;
    }

    public String mobile() {
        return mobile;
    }

    public String normalizedMobile() {
        return normalizedMobile;
    }

    public String whatsapp() {
        return whatsapp;
    }

    public String normalizedWhatsapp() {
        return normalizedWhatsapp;
    }

    public boolean primaryContact() {
        return primaryContact;
    }

    public String remark() {
        return remark;
    }

    public Set<Change> changes() {
        return changes.isEmpty() ? Set.of() : Collections.unmodifiableSet(EnumSet.copyOf(changes));
    }

    private static String requireValidName(String rawName) {
        if (rawName == null || rawName.isBlank()) {
            throw new InvalidParameterException("联系人 name 不能为空");
        }
        String trimmed = rawName.trim();
        if (trimmed.length() > MAX_NAME_LENGTH) {
            throw new InvalidParameterException("联系人 name 长度不能超过 " + MAX_NAME_LENGTH);
        }
        return trimmed;
    }

    private static String normalizeOptionalText(String raw, int maxLen, String field) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.length() > maxLen) {
            throw new InvalidParameterException(field + " 长度不能超过 " + maxLen);
        }
        return trimmed;
    }

    private static String normalizeOptionalRemark(String rawRemark) {
        if (rawRemark == null) {
            return null;
        }
        if (rawRemark.length() > MAX_REMARK_LENGTH) {
            throw new InvalidParameterException("remark 长度不能超过 " + MAX_REMARK_LENGTH);
        }
        return rawRemark;
    }
}

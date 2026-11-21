package com.codecodify.crm.core.modules.customer.profile.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerView;
import com.codecodify.crm.core.modules.customer.profile.domain.model.Customer;
import com.codecodify.crm.core.modules.customer.profile.domain.model.CustomerLevel;
import com.codecodify.crm.core.modules.customer.profile.domain.model.CustomerStage;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/**
 * 客户公司表持久化对象，对应 crm_customer 表。
 * 内聚承担与领域聚合 {@link Customer} 及只读视图 {@link CustomerView} 的双向映射职责。
 */
@Getter
@Setter
@TableName("crm_customer")
public class CustomerPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private String name;
    private String normalizedName;
    private String website;
    private String domain;
    private String countryCode;
    private String level;
    private String stage;
    private String source;
    private String tags;
    private Long ownerUserId;
    private Long deptId;
    private Instant ownerTime;
    private Long preOwnerUserId;
    private Instant poolEnteredTime;
    private String poolReason;
    private Long poolGroupId;
    private Boolean dealStatus;
    private Boolean lockStatus;
    private Instant contactLastTime;
    private Instant contactNextTime;
    private String remark;
    private Long creator;
    private Instant createTime;
    private Long updater;
    private Instant updateTime;
    @TableLogic
    private Long deletedMillis = 0L;

    static CustomerPO fromNew(Customer customer, long operator, Instant now) {
        var row = new CustomerPO();
        row.name = customer.name();
        row.normalizedName = customer.normalizedName();
        row.website = customer.website();
        row.domain = customer.domain();
        row.countryCode = customer.countryCode();
        row.level = customer.level().name();
        row.stage = customer.stage().name();
        row.source = customer.source();
        row.tags = customer.tags();
        row.ownerUserId = customer.ownerUserId();
        row.deptId = customer.deptId();
        row.ownerTime = customer.ownerTime();
        row.preOwnerUserId = customer.preOwnerUserId();
        row.poolEnteredTime = customer.poolEnteredTime();
        row.poolReason = customer.poolReason();
        row.poolGroupId = customer.poolGroupId();
        row.dealStatus = customer.dealStatus();
        row.lockStatus = customer.lockStatus();
        row.contactLastTime = customer.contactLastTime();
        row.contactNextTime = customer.contactNextTime();
        row.remark = customer.remark();
        row.creator = operator;
        row.createTime = now;
        row.updater = operator;
        row.updateTime = now;
        return row;
    }

    Customer toDomain() {
        return Customer.restore(
                id,
                name,
                normalizedName,
                website,
                domain,
                countryCode,
                CustomerLevel.fromCodeOrDefault(level),
                CustomerStage.fromCodeOrDefault(stage),
                source,
                tags,
                ownerUserId,
                deptId,
                ownerTime,
                preOwnerUserId,
                poolEnteredTime,
                poolReason,
                poolGroupId == null ? 0L : poolGroupId,
                Boolean.TRUE.equals(dealStatus),
                Boolean.TRUE.equals(lockStatus),
                contactLastTime,
                contactNextTime,
                remark).withCreateTime(createTime);
    }

    CustomerView toView() {
        return new CustomerView(
                id,
                name,
                website,
                domain,
                countryCode,
                level,
                stage,
                source,
                tags,
                ownerUserId,
                deptId,
                ownerTime,
                preOwnerUserId,
                poolEnteredTime,
                poolReason,
                poolGroupId == null ? 0L : poolGroupId,
                Boolean.TRUE.equals(dealStatus),
                Boolean.TRUE.equals(lockStatus),
                contactLastTime,
                contactNextTime,
                remark,
                createTime,
                null,
                null);
    }
}

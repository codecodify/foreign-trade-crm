package com.codecodify.crm.core.modules.activity.followup.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.codecodify.crm.core.modules.activity.followup.application.dto.FollowUpView;
import com.codecodify.crm.core.modules.activity.followup.domain.model.FollowUp;
import com.codecodify.crm.core.modules.activity.followup.domain.model.FollowUpBizType;
import com.codecodify.crm.core.modules.activity.followup.domain.model.FollowUpTarget;
import com.codecodify.crm.core.modules.activity.followup.domain.model.FollowUpWay;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * 销售跟进记录持久化对象，对应 {@code crm_follow_up} 表。
 * 内聚承担与领域聚合 {@link FollowUp} 及只读视图 {@link FollowUpView} 的转换职责。
 */
@Getter
@Setter
@NoArgsConstructor
@TableName("crm_follow_up")
public class FollowUpPO {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    private String bizType;

    private Long bizId;

    private Long customerId;

    private Long contactId;

    private String followUpWay;

    private String content;

    private Instant followUpTime;

    private Instant nextContactTime;

    private Long ownerUserId;

    private Long deptId;

    private Long creator;

    private Instant createTime;

    private Long updater;

    private Instant updateTime;

    @TableField("deleted_millis")
    @TableLogic(value = "0", delval = "ROUND(UNIX_TIMESTAMP(UTC_TIMESTAMP(3)) * 1000)")
    private Long deletedMillis;

    static FollowUpPO fromNew(FollowUp followUp, long operator, Instant now) {
        var po = new FollowUpPO();
        po.setBizType(followUp.bizType().code());
        po.setBizId(followUp.bizId());
        po.setCustomerId(followUp.customerId());
        po.setContactId(followUp.contactId());
        po.setFollowUpWay(followUp.followUpWay().name());
        po.setContent(followUp.content());
        po.setFollowUpTime(followUp.followUpTime());
        po.setNextContactTime(followUp.nextContactTime());
        po.setOwnerUserId(followUp.ownerUserId());
        po.setDeptId(followUp.deptId());
        po.setCreator(operator);
        po.setCreateTime(now);
        po.setUpdater(operator);
        po.setUpdateTime(now);
        po.setDeletedMillis(0L);
        return po;
    }

    FollowUp toDomain() {
        FollowUpTarget target = new FollowUpTarget(
                FollowUpBizType.fromCode(bizType),
                bizId,
                customerId,
                contactId);
        return FollowUp.restore(
                id,
                target,
                FollowUpWay.fromCode(followUpWay),
                content,
                followUpTime,
                nextContactTime,
                ownerUserId,
                deptId);
    }

    FollowUpView toView() {
        return new FollowUpView(
                id,
                bizType,
                bizId,
                customerId,
                contactId,
                null,
                followUpWay,
                content,
                followUpTime,
                nextContactTime,
                ownerUserId,
                null,
                deptId,
                createTime);
    }
}

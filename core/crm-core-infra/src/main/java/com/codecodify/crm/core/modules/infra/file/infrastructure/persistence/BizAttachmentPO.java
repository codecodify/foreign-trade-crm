package com.codecodify.crm.core.modules.infra.file.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.codecodify.crm.core.modules.infra.file.domain.model.BizAttachment;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * 业务单据附件关联持久化对象，对应表 {@code crm_biz_attachment}。
 */
@Getter
@Setter
@NoArgsConstructor
@TableName("crm_biz_attachment")
public class BizAttachmentPO {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    private String bizType;
    private Long bizId;
    private Long fileId;
    private String category;
    private String remark;

    private Long creator;
    private Instant createTime;
    private Long updater;
    private Instant updateTime;

    @TableField("deleted_millis")
    @TableLogic(value = "0", delval = "ROUND(UNIX_TIMESTAMP(UTC_TIMESTAMP(3)) * 1000)")
    private Long deletedMillis;

    static BizAttachmentPO fromNew(BizAttachment attachment, long operator, Instant now) {
        var po = new BizAttachmentPO();
        po.setBizType(attachment.bizType());
        po.setBizId(attachment.bizId());
        po.setFileId(attachment.fileId());
        po.setCategory(attachment.category());
        po.setRemark(attachment.remark());
        po.setCreator(operator);
        po.setCreateTime(now);
        po.setUpdater(operator);
        po.setUpdateTime(now);
        po.setDeletedMillis(0L);
        return po;
    }

    BizAttachment toDomain() {
        return new BizAttachment(
                id,
                bizType,
                bizId == null ? 0L : bizId,
                fileId == null ? 0L : fileId,
                category,
                remark,
                creator == null ? 0L : creator,
                createTime);
    }
}

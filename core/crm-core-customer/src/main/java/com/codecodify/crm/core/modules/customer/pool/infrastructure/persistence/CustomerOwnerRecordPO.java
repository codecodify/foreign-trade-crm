package com.codecodify.crm.core.modules.customer.pool.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.codecodify.crm.core.modules.customer.pool.application.dto.OwnerRecordView;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * 对应数据库表 {@code crm_customer_owner_record}（只增不删的客户归属变更流水表）。
 */
@Getter
@Setter
@NoArgsConstructor
@TableName("crm_customer_owner_record")
public class CustomerOwnerRecordPO {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    private Long customerId;

    private Integer actionType;

    private Long fromUserId;

    private Long toUserId;

    private Long operatorUserId;

    private String reason;

    private Instant createTime;

    /** 构造待插入的归属变更流水行。 */
    static CustomerOwnerRecordPO fromNew(
            long customerId,
            int actionType,
            Long fromUserId,
            Long toUserId,
            long operatorUserId,
            String reason,
            Instant createTime) {
        var po = new CustomerOwnerRecordPO();
        po.setCustomerId(customerId);
        po.setActionType(actionType);
        po.setFromUserId(fromUserId);
        po.setToUserId(toUserId);
        po.setOperatorUserId(operatorUserId);
        po.setReason(reason);
        po.setCreateTime(createTime);
        return po;
    }

    /** 转换为应用层只读视图。 */
    OwnerRecordView toView() {
        return new OwnerRecordView(
                id,
                customerId,
                actionType == null ? 0 : actionType,
                fromUserId,
                null,
                toUserId,
                null,
                operatorUserId == null ? 0L : operatorUserId,
                null,
                reason,
                createTime);
    }
}

package com.codecodify.crm.core.modules.customer.pool.application.port;

import com.codecodify.crm.core.modules.customer.pool.application.dto.OwnerRecordView;

import java.time.Instant;
import java.util.List;

/**
 * 客户归属变更流水写入与查询端口。
 */
public interface CustomerOwnerRecordPort {

    /** 追加一条客户归属变更流水（只增不删）。 */
    void appendRecord(
            long customerId,
            int actionType,
            Long fromUserId,
            Long toUserId,
            long operatorUserId,
            String reason,
            Instant createTime);

    /** 按发生时间倒序（同毫秒按 ID 倒序）查询指定客户的归属变更流水。 */
    List<OwnerRecordView> listByCustomerId(long customerId);
}

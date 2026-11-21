package com.codecodify.crm.core.modules.customer.pool.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * 对应数据库表 {@code crm_customer_claim_log}（只增不删的公海月度领取计数流水表）。
 */
@Getter
@Setter
@NoArgsConstructor
@TableName("crm_customer_claim_log")
public class CustomerClaimLogPO {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    private Long customerId;

    private Long userId;

    private Integer claimYearMonth;

    private Instant claimTime;

    /** 构造待插入的公海领取日志行。 */
    static CustomerClaimLogPO fromNew(long customerId, long userId, int claimYearMonth, Instant claimTime) {
        var po = new CustomerClaimLogPO();
        po.setCustomerId(customerId);
        po.setUserId(userId);
        po.setClaimYearMonth(claimYearMonth);
        po.setClaimTime(claimTime);
        return po;
    }
}

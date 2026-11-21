package com.codecodify.crm.core.modules.customer.pool.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 公海月度领取计数流水表（{@code crm_customer_claim_log}）MyBatis-Plus Mapper。
 */
@Mapper
public interface CustomerClaimLogMapper extends BaseMapper<CustomerClaimLogPO> {

    /** 统计指定员工在给定自然月（yyyyMM）内的公海主动领取次数。 */
    @Select("""
            SELECT COUNT(*)
            FROM crm_customer_claim_log
            WHERE user_id = #{userId}
              AND claim_year_month = #{claimYearMonth}
            """)
    long countByUserAndMonth(@Param("userId") long userId,
                             @Param("claimYearMonth") int claimYearMonth);
}

package com.codecodify.crm.core.modules.customer.pool.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 客户归属变更流水表（{@code crm_customer_owner_record}）MyBatis-Plus Mapper。
 */
@Mapper
public interface CustomerOwnerRecordMapper extends BaseMapper<CustomerOwnerRecordPO> {
}

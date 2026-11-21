package com.codecodify.crm.core.modules.customer.pool.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 公海与私海额度规则配置表（{@code crm_customer_pool_config}）MyBatis-Plus Mapper。
 */
@Mapper
public interface CustomerPoolConfigMapper extends BaseMapper<CustomerPoolConfigPO> {

    /** 加行锁读取单行公海配置，使同一事务内的额度计数与配置更新串行化。 */
    @Select("""
            SELECT *
            FROM crm_customer_pool_config
            WHERE id = #{id} AND deleted_millis = 0
            FOR UPDATE
            """)
    CustomerPoolConfigPO selectByIdForUpdate(@Param("id") long id);
}

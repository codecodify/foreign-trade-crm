package com.codecodify.crm.core.modules.system.currency.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 企业币种设置单行配置表（{@code sys_currency_config}）MyBatis-Plus Mapper。
 */
@Mapper
public interface CurrencyConfigMapper extends BaseMapper<CurrencyConfigPO> {

    /** 加行锁读取未删除的币种设置，使同一时刻只有一个事务能修改主币种与固定汇率。 */
    @Select("""
            SELECT *
            FROM sys_currency_config
            WHERE id = #{id} AND deleted_millis = 0
            FOR UPDATE
            """)
    CurrencyConfigPO selectByIdForUpdate(@Param("id") long id);
}

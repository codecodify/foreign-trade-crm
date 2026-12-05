package com.codecodify.crm.core.modules.system.currency.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.Instant;
import java.util.List;

/**
 * 固定汇率表（{@code sys_currency_rate}）MyBatis-Plus Mapper。
 */
@Mapper
public interface CurrencyRateMapper extends BaseMapper<CurrencyRatePO> {

    /** 查询全部有效固定汇率，按币种升序。 */
    @Select("""
            SELECT id, currency, rate, creator, create_time, updater, update_time, deleted_millis
            FROM sys_currency_rate
            WHERE deleted_millis = 0
            ORDER BY currency ASC
            """)
    List<CurrencyRatePO> selectActiveRates();

    /** 按主键逻辑删除一条固定汇率并写入删除审计，返回影响行数。 */
    @Update("""
            UPDATE sys_currency_rate
            SET deleted_millis = #{deletedMillis}, updater = #{operator}, update_time = #{updateTime}
            WHERE id = #{id} AND deleted_millis = 0
            """)
    int logicalDeleteWithAudit(@Param("id") long id,
                               @Param("operator") long operator,
                               @Param("updateTime") Instant updateTime,
                               @Param("deletedMillis") long deletedMillis);
}

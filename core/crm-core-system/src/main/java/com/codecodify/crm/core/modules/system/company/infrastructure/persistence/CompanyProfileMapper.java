package com.codecodify.crm.core.modules.system.company.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 企业抬头单行配置表（{@code sys_company_profile}）MyBatis-Plus Mapper。
 */
@Mapper
public interface CompanyProfileMapper extends BaseMapper<CompanyProfilePO> {

    /** 加行锁读取未删除的企业抬头配置。 */
    @Select("""
            SELECT *
            FROM sys_company_profile
            WHERE id = #{id} AND deleted_millis = 0
            FOR UPDATE
            """)
    CompanyProfilePO selectByIdForUpdate(@Param("id") long id);
}

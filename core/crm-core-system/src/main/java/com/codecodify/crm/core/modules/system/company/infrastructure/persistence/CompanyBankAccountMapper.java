package com.codecodify.crm.core.modules.system.company.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.Instant;
import java.util.List;

/**
 * 企业多币种收款银行账户表（{@code sys_company_bank_account}）MyBatis-Plus Mapper。
 */
@Mapper
public interface CompanyBankAccountMapper extends BaseMapper<CompanyBankAccountPO> {

    /** 查询全部未删除收款账户，按排序号与 ID 升序。 */
    @Select("""
            SELECT id, currency, account_label, beneficiary_name, bank_name, bank_address,
                   account_no, swift_code, iban, is_default, sort, remark,
                   creator, create_time, updater, update_time, deleted_millis
            FROM sys_company_bank_account
            WHERE deleted_millis = 0
            ORDER BY sort ASC, id ASC
            """)
    List<CompanyBankAccountPO> selectActiveAccounts();

    /** 按主键逻辑删除收款账户并记录审计字段。 */
    @Update("""
            UPDATE sys_company_bank_account
            SET deleted_millis = #{deletedMillis}, updater = #{operator}, update_time = #{updateTime}
            WHERE id = #{id} AND deleted_millis = 0
            """)
    int logicalDeleteWithAudit(@Param("id") long id,
                               @Param("operator") long operator,
                               @Param("updateTime") Instant updateTime,
                               @Param("deletedMillis") long deletedMillis);
}

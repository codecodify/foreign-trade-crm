package com.codecodify.crm.core.modules.mail.mailbox.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.Instant;
import java.util.List;

/**
 * 企业邮箱账号配置表（{@code crm_mail_account}）MyBatis-Plus Mapper。
 */
@Mapper
public interface MailAccountMapper extends BaseMapper<MailAccountPO> {

    @Select("""
            SELECT *
            FROM crm_mail_account
            WHERE id = #{id} AND deleted_millis = 0
            """)
    MailAccountPO selectRawById(@Param("id") long id);

    @Select("""
            SELECT *
            FROM crm_mail_account
            WHERE id = #{id} AND deleted_millis = 0
            FOR UPDATE
            """)
    MailAccountPO selectByIdForUpdate(@Param("id") long id);

    @Select("""
            SELECT *
            FROM crm_mail_account
            WHERE owner_user_id = #{ownerUserId}
              AND email_address = #{emailAddress}
              AND deleted_millis = 0
            LIMIT 1
            """)
    MailAccountPO selectByOwnerAndEmail(@Param("ownerUserId") long ownerUserId,
                                        @Param("emailAddress") String emailAddress);

    @Select("""
            SELECT *
            FROM crm_mail_account
            WHERE owner_user_id = #{ownerUserId}
              AND deleted_millis = 0
            ORDER BY id ASC
            """)
    List<MailAccountPO> selectByOwnerUserId(@Param("ownerUserId") long ownerUserId);

    @Select("""
            SELECT *
            FROM crm_mail_account
            WHERE enabled = 1
              AND sync_enabled = 1
              AND deleted_millis = 0
            ORDER BY id ASC
            """)
    List<MailAccountPO> selectEnabledSyncAccounts();

    @Update("""
            UPDATE crm_mail_account
            SET deleted_millis = #{deletedMillis},
                updater = #{operator},
                update_time = #{updateTime}
            WHERE id = #{id} AND deleted_millis = 0
            """)
    int logicalDeleteWithAudit(@Param("id") long id,
                               @Param("operator") long operator,
                               @Param("updateTime") Instant updateTime,
                               @Param("deletedMillis") long deletedMillis);
}

package com.codecodify.crm.core.modules.mail.mailbox.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.Instant;
import java.util.List;

/**
 * 业务往来邮件表（{@code crm_mail_message}）MyBatis-Plus Mapper。
 */
@Mapper
public interface MailMessageMapper extends BaseMapper<MailMessagePO> {

    @Select("""
            SELECT *
            FROM crm_mail_message
            WHERE id = #{id} AND deleted_millis = 0
            """)
    MailMessagePO selectRawById(@Param("id") long id);

    @Select("""
            SELECT COUNT(*)
            FROM crm_mail_message
            WHERE account_id = #{accountId}
              AND message_uid = #{messageUid}
              AND deleted_millis = 0
            """)
    long countByAccountAndUid(@Param("accountId") long accountId,
                              @Param("messageUid") long messageUid);

    @Select("""
            SELECT COUNT(*)
            FROM crm_mail_message
            WHERE owner_user_id = #{ownerUserId}
              AND direction = 'OUTBOUND'
              AND sent_at >= #{since}
              AND deleted_millis = 0
            """)
    long countOutboundSince(@Param("ownerUserId") long ownerUserId,
                            @Param("since") Instant since);

    @Update("""
            UPDATE crm_mail_message
            SET read_flag = 1,
                updater = #{operator},
                update_time = #{updateTime}
            WHERE id = #{id} AND read_flag = 0 AND deleted_millis = 0
            """)
    int markReadById(@Param("id") long id,
                     @Param("operator") long operator,
                     @Param("updateTime") Instant updateTime);

    @Select("""
            SELECT *
            FROM crm_mail_message
            WHERE customer_id = #{customerId}
              AND deleted_millis = 0
            ORDER BY sent_at DESC, id DESC
            LIMIT #{limit}
            """)
    List<MailMessagePO> selectByCustomerId(@Param("customerId") long customerId,
                                           @Param("limit") int limit);

    @Select("""
            SELECT *
            FROM crm_mail_message
            WHERE inquiry_id = #{inquiryId}
              AND deleted_millis = 0
            ORDER BY sent_at DESC, id DESC
            LIMIT #{limit}
            """)
    List<MailMessagePO> selectByInquiryId(@Param("inquiryId") long inquiryId,
                                          @Param("limit") int limit);
}

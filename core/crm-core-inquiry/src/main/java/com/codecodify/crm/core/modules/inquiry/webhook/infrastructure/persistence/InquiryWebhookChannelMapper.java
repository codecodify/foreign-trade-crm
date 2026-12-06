package com.codecodify.crm.core.modules.inquiry.webhook.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.Instant;
import java.util.List;

/**
 * 询盘 Webhook 渠道表（{@code crm_inquiry_webhook_channel}）MyBatis-Plus Mapper。
 */
@Mapper
public interface InquiryWebhookChannelMapper extends BaseMapper<InquiryWebhookChannelPO> {

    @Select("""
            SELECT *
            FROM crm_inquiry_webhook_channel
            WHERE deleted_millis = 0
            ORDER BY id DESC
            """)
    List<InquiryWebhookChannelPO> selectAllActive();

    @Select("""
            SELECT *
            FROM crm_inquiry_webhook_channel
            WHERE id = #{id} AND deleted_millis = 0
            """)
    InquiryWebhookChannelPO selectRawById(@Param("id") long id);

    @Select("""
            SELECT *
            FROM crm_inquiry_webhook_channel
            WHERE id = #{id} AND deleted_millis = 0
            FOR UPDATE
            """)
    InquiryWebhookChannelPO selectByIdForUpdate(@Param("id") long id);

    @Select("""
            SELECT *
            FROM crm_inquiry_webhook_channel
            WHERE channel_key = #{channelKey} AND deleted_millis = 0
            LIMIT 1
            """)
    InquiryWebhookChannelPO selectByChannelKey(@Param("channelKey") String channelKey);

    @Select("""
            SELECT COUNT(*)
            FROM crm_inquiry_webhook_channel
            WHERE channel_key = #{channelKey} AND deleted_millis = 0
            """)
    long countActiveByChannelKey(@Param("channelKey") String channelKey);

    @Update("""
            UPDATE crm_inquiry_webhook_channel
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

package com.codecodify.crm.core.modules.inquiry.webhook.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.codecodify.crm.core.modules.inquiry.webhook.application.dto.WebhookChannelView;
import com.codecodify.crm.core.modules.inquiry.webhook.domain.model.InquiryWebhookChannel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * 询盘 Webhook 接收渠道持久化对象，对应表 {@code crm_inquiry_webhook_channel}。
 */
@Getter
@Setter
@NoArgsConstructor
@TableName("crm_inquiry_webhook_channel")
public class InquiryWebhookChannelPO {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    private String name;
    private String channelKey;
    private String signingSecret;
    private String defaultSource;
    private Long defaultProductCategoryId;
    private Integer rateLimitPerMin;
    private Boolean enabled;
    private String remark;

    private Long creator;
    private Instant createTime;
    private Long updater;
    private Instant updateTime;

    @TableField("deleted_millis")
    @TableLogic(value = "0", delval = "ROUND(UNIX_TIMESTAMP(UTC_TIMESTAMP(3)) * 1000)")
    private Long deletedMillis;

    static InquiryWebhookChannelPO fromNew(InquiryWebhookChannel channel, long operator, Instant now) {
        var po = new InquiryWebhookChannelPO();
        po.setName(channel.name());
        po.setChannelKey(channel.channelKey());
        po.setSigningSecret(channel.signingSecret());
        po.setDefaultSource(channel.defaultSource());
        po.setDefaultProductCategoryId(channel.defaultProductCategoryId());
        po.setRateLimitPerMin(channel.rateLimitPerMin());
        po.setEnabled(channel.enabled());
        po.setRemark(channel.remark());
        po.setCreator(operator);
        po.setCreateTime(now);
        po.setUpdater(operator);
        po.setUpdateTime(now);
        po.setDeletedMillis(0L);
        return po;
    }

    InquiryWebhookChannel toDomain() {
        return InquiryWebhookChannel.reconstitute(
                id == null ? 0L : id,
                name,
                channelKey,
                signingSecret,
                defaultSource,
                defaultProductCategoryId,
                rateLimitPerMin == null ? 60 : rateLimitPerMin,
                Boolean.TRUE.equals(enabled),
                remark);
    }

    WebhookChannelView toView() {
        return new WebhookChannelView(
                id == null ? 0L : id,
                name,
                channelKey,
                InquiryWebhookChannel.maskSecret(signingSecret),
                defaultSource,
                defaultProductCategoryId,
                rateLimitPerMin == null ? 60 : rateLimitPerMin,
                Boolean.TRUE.equals(enabled),
                remark,
                createTime,
                updateTime);
    }
}

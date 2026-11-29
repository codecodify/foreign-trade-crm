package com.codecodify.crm.core.modules.inquiry.inbox.adapter.web.request;

import com.codecodify.crm.core.modules.inquiry.inbox.application.dto.InquiryCreateCommand;
import com.codecodify.crm.core.modules.inquiry.support.web.binding.StrictInquiryIdDeserializer;
import com.codecodify.crm.core.modules.inquiry.support.web.binding.StrictInquiryIntegerDeserializer;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * 接收或录入外贸询盘 HTTP 请求体。
 */
public record InquiryCreateRequest(
        @Size(max = 32, message = "来源渠道长度不能超过 32 个字符")
        String source,

        @NotBlank(message = "询盘主题不能为空")
        @Size(max = 255, message = "询盘主题长度不能超过 255 个字符")
        String subject,

        @NotBlank(message = "询盘内容不能为空")
        @Size(max = 4_000, message = "询盘内容长度不能超过 4000 个字符")
        String content,

        @Size(max = 255, message = "发件人公司名长度不能超过 255 个字符")
        String companyName,

        @Size(max = 128, message = "联系人姓名长度不能超过 128 个字符")
        String contactName,

        @Size(max = 255, message = "发件人邮箱长度不能超过 255 个字符")
        String email,

        @Size(max = 64, message = "发件人电话长度不能超过 64 个字符")
        String mobile,

        @Size(max = 64, message = "WhatsApp 号码长度不能超过 64 个字符")
        String whatsapp,

        @Size(max = 255, message = "发件人网址长度不能超过 255 个字符")
        String website,

        @Size(max = 16, message = "国家/地区代码长度不能超过 16 个字符")
        String countryCode,

        @JsonDeserialize(using = StrictInquiryIdDeserializer.class)
        Long productId,

        @JsonDeserialize(using = StrictInquiryIdDeserializer.class)
        Long productCategoryId,

        @JsonDeserialize(using = StrictInquiryIntegerDeserializer.class)
        Integer expectedQuantity,

        @JsonDeserialize(using = StrictInquiryIdDeserializer.class)
        Long ownerUserId) {

    public InquiryCreateCommand toCommand() {
        return new InquiryCreateCommand(
                source,
                subject,
                content,
                companyName,
                contactName,
                email,
                mobile,
                whatsapp,
                website,
                countryCode,
                productId,
                productCategoryId,
                expectedQuantity,
                ownerUserId);
    }
}

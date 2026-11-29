package com.codecodify.crm.core.modules.lead.lead.adapter.web.request;

import com.codecodify.crm.core.modules.lead.lead.application.dto.LeadCreateCommand;
import com.codecodify.crm.core.modules.lead.support.web.binding.StrictLeadIdDeserializer;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.time.Instant;

/**
 * 新建外贸线索 HTTP 请求体。
 */
public record LeadCreateRequest(
        @NotBlank(message = "线索名称不能为空")
        @Size(max = 255, message = "线索名称长度不能超过 255 个字符")
        String name,

        @Size(max = 128, message = "联系人姓名长度不能超过 128 个字符")
        String contactName,

        @Size(max = 128, message = "联系人职位长度不能超过 128 个字符")
        String contactTitle,

        @Size(max = 255, message = "联系邮箱长度不能超过 255 个字符")
        String email,

        @Size(max = 64, message = "联系电话长度不能超过 64 个字符")
        String mobile,

        @Size(max = 64, message = "WhatsApp 号码长度不能超过 64 个字符")
        String whatsapp,

        @Size(max = 255, message = "网址长度不能超过 255 个字符")
        String website,

        @Size(max = 16, message = "国家/地区代码长度不能超过 16 个字符")
        String countryCode,

        @Size(max = 64, message = "来源渠道长度不能超过 64 个字符")
        String source,

        @Size(max = 500, message = "意向产品与需求说明长度不能超过 500 个字符")
        String productIntent,

        @JsonDeserialize(using = StrictLeadIdDeserializer.class)
        Long ownerUserId,

        Instant contactNextTime,

        @Size(max = 1_000, message = "备注长度不能超过 1000 个字符")
        String remark) {

    public LeadCreateCommand toCommand() {
        return new LeadCreateCommand(
                name,
                contactName,
                contactTitle,
                email,
                mobile,
                whatsapp,
                website,
                countryCode,
                source,
                productIntent,
                ownerUserId,
                contactNextTime,
                remark);
    }
}

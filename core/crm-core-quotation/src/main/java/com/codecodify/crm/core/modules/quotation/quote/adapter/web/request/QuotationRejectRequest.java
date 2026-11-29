package com.codecodify.crm.core.modules.quotation.quote.adapter.web.request;

import com.codecodify.crm.core.modules.quotation.support.web.binding.StrictQuotationIdDeserializer;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * 主管驳回待审批报价单 HTTP 请求体。
 */
public record QuotationRejectRequest(
        @NotNull(message = "报价单 ID 不能为空")
        @JsonDeserialize(using = StrictQuotationIdDeserializer.class)
        Long id,

        @Size(max = 255, message = "驳回原因长度不能超过 255 个字符")
        String rejectReason) {
}

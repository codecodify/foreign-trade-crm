package com.codecodify.crm.core.modules.quotation.quote.adapter.web.request;

import com.codecodify.crm.core.modules.quotation.support.web.binding.StrictQuotationIdDeserializer;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * 报价单按主键动作（提交/审批通过/撤回/发送/客户确认）HTTP 请求体。
 */
public record QuotationIdRequest(
        @NotNull(message = "报价单 ID 不能为空")
        @JsonDeserialize(using = StrictQuotationIdDeserializer.class)
        Long id) {
}

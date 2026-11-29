package com.codecodify.crm.core.modules.quotation.quote.adapter.web.request;

import com.codecodify.crm.core.modules.quotation.support.web.binding.StrictQuotationIdDeserializer;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * 一键将报价单转化为形式发票（PI）HTTP 请求体。
 */
public record QuotationConvertToPiRequest(
        @NotNull(message = "报价单 ID 不能为空")
        @JsonDeserialize(using = StrictQuotationIdDeserializer.class)
        Long id,

        @Size(max = 64, message = "PI 编号长度不能超过 64 个字符")
        String piNo) {
}

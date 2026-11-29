package com.codecodify.crm.core.modules.quotation.quote.adapter.web.response;

/**
 * 报价单一键转化为形式发票（PI）后的响应 DTO。
 */
public record QuotationConvertToPiResponse(String quotationId, String piNo) {

    public static QuotationConvertToPiResponse of(long quotationId, String piNo) {
        return new QuotationConvertToPiResponse(Long.toString(quotationId), piNo);
    }
}

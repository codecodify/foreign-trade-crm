package com.codecodify.crm.core.modules.quotation.api;

import com.codecodify.crm.core.modules.quotation.api.dto.QuotationDto;

import java.util.Optional;

/**
 * 外贸报价单与形式发票（PI）跨模块只读查询接口（供下游销售订单 order 及数据看板 statistics 调用）。
 */
public interface QuotationApi {

    /** 按主键查询未删除的外贸报价单（含产品明细）；不存在或已删除时返回 {@link Optional#empty()}。 */
    Optional<QuotationDto> getQuotation(long id);
}

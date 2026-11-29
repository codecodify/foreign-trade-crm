package com.codecodify.crm.core.modules.quotation.api;

import com.codecodify.crm.core.modules.quotation.api.dto.QuotationDto;

import java.util.Optional;

/**
 * 外贸报价单与形式发票（PI）跨模块只读查询接口（供下游销售订单 order 及数据看板 statistics 调用）。
 */
public interface QuotationApi {

    /** 按主键查询未删除的外贸报价单（含产品明细）；不存在或已删除时返回 {@link Optional#empty()}。 */
    Optional<QuotationDto> getQuotation(long id);

    /**
     * 在调用方写事务内对报价单行加排他锁并返回未删除的外贸报价单（含产品明细）；
     * 不存在或已删除时返回 {@link Optional#empty()}。
     * <p>供下游销售订单（{@code order}）从报价单/PI 转订单或绑定报价单时调用（先锁父行、再写子单据）。
     * 必须在写事务内调用（{@code Propagation.MANDATORY}）。
     */
    default Optional<QuotationDto> lockQuotation(long id) {
        throw new UnsupportedOperationException("lockQuotation 未实现");
    }
}

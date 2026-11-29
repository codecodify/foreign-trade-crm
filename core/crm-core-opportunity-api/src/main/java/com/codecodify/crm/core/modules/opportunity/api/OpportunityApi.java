package com.codecodify.crm.core.modules.opportunity.api;

import com.codecodify.crm.core.modules.opportunity.api.dto.OpportunityDto;

import java.util.Optional;

/**
 * 外贸商机跨模块查询与阶段联动接口。
 * 仅返回未删除的商机记录；供下游报价单（quotation）、销售订单（order）及看板统计（statistics）模块调用。
 */
public interface OpportunityApi {

    /** 按主键查询未删除的外贸商机（含意向产品明细）；不存在或已删除时返回 {@link Optional#empty()}。 */
    Optional<OpportunityDto> getOpportunity(long id);

    /**
     * 校验指定商机存在、未删除且归属于指定客户。
     *
     * @param opportunityId 商机 ID
     * @param customerId    期望归属的客户 ID
     */
    void validateOpportunityBelongsToCustomer(long opportunityId, long customerId);
}

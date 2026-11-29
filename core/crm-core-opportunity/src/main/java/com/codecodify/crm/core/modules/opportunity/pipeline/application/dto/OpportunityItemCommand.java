package com.codecodify.crm.core.modules.opportunity.pipeline.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.math.BigDecimal;

/**
 * 商机意向产品明细命令。
 */
public record OpportunityItemCommand(
        long productId,
        int quantity,
        BigDecimal unitPrice,
        String remark) {

    public OpportunityItemCommand {
        if (productId <= 0L) {
            throw new InvalidParameterException("productId 必须大于 0");
        }
        if (quantity < 1) {
            throw new InvalidParameterException("quantity 必须大于等于 1");
        }
    }
}

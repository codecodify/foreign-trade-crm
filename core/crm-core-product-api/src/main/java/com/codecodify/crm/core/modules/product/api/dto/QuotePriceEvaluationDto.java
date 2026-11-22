package com.codecodify.crm.core.modules.product.api.dto;

import java.math.BigDecimal;

/**
 * 报价单价评估结果 DTO（不直接暴露底价与成本价具体金额，仅供判断阶梯指导价与是否触发审批）。
 *
 * @param productId            产品 ID
 * @param sku                  产品 SKU
 * @param currency             定价主币种
 * @param quantity             采购数量
 * @param moq                  产品最小起订量
 * @param belowMoq             采购数量是否低于最小起订量
 * @param recommendedUnitPrice 该采购数量匹配到的阶梯建议单价（未命中阶梯时为基准销售单价）
 * @param quotedUnitPrice      本次拟报单价
 * @param belowFloorPrice      拟报单价是否低于销售底价（为 true 时需触发主管审批）
 */
public record QuotePriceEvaluationDto(
        long productId,
        String sku,
        String currency,
        int quantity,
        int moq,
        boolean belowMoq,
        BigDecimal recommendedUnitPrice,
        BigDecimal quotedUnitPrice,
        boolean belowFloorPrice) {
}

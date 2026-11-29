package com.codecodify.crm.core.modules.quotation.quote.application;

import com.codecodify.crm.core.modules.quotation.api.PricingCalculator;
import com.codecodify.crm.core.modules.quotation.api.dto.PricingCalculationInput;
import com.codecodify.crm.core.modules.quotation.api.dto.PricingCalculationResult;
import com.codecodify.crm.core.modules.quotation.quote.domain.model.QuotationTermsAndPricing;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Core 默认的标准外贸十进制计价器实现（对齐 Core项目目录结构 §4.2，支持单客户定制行业计价器通过 {@code @Primary} 覆盖）。
 */
@Component
class DefaultStandardPricingCalculator implements PricingCalculator {

    static final BigDecimal MAX_AUTO_APPROVE_DISCOUNT_PERCENT = new BigDecimal("5.00");
    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100.00");

    @Override
    public PricingCalculationResult calculate(PricingCalculationInput input) {
        Objects.requireNonNull(input, "PricingCalculationInput 不能为空");
        BigDecimal itemsTotal = QuotationTermsAndPricing.normalizeNonNegativeAmount(
                input.itemsTotalAmount(), "itemsTotalAmount");
        BigDecimal discountPercent = QuotationTermsAndPricing.normalizeDiscountPercent(
                input.discountPercent());
        BigDecimal freight = QuotationTermsAndPricing.normalizeNonNegativeAmount(
                input.freightAmount(), "freightAmount");
        BigDecimal insurance = QuotationTermsAndPricing.normalizeNonNegativeAmount(
                input.insuranceAmount(), "insuranceAmount");

        BigDecimal factor = ONE_HUNDRED.subtract(discountPercent);
        BigDecimal discountedGoods = itemsTotal
                .multiply(factor)
                .divide(ONE_HUNDRED, QuotationTermsAndPricing.MONEY_SCALE, RoundingMode.HALF_UP);
        BigDecimal totalAmount = discountedGoods
                .add(freight)
                .add(insurance)
                .setScale(QuotationTermsAndPricing.MONEY_SCALE, RoundingMode.HALF_UP);

        boolean discountExceedsThreshold =
                discountPercent.compareTo(MAX_AUTO_APPROVE_DISCOUNT_PERCENT) > 0;
        boolean approvalRequired = input.hasAnyBelowFloorPrice() || discountExceedsThreshold;

        return new PricingCalculationResult(
                itemsTotal,
                discountedGoods,
                totalAmount,
                approvalRequired);
    }
}

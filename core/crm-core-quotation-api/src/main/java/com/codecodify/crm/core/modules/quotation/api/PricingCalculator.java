package com.codecodify.crm.core.modules.quotation.api;

import com.codecodify.crm.core.modules.quotation.api.dto.PricingCalculationInput;
import com.codecodify.crm.core.modules.quotation.api.dto.PricingCalculationResult;

/**
 * 外贸报价单整单计价与折扣审批红线计算器扩展接口（对齐 Core项目目录结构 §4.2）：
 * Core 模块内置标准十进制计价实现，单客户定制版可提供行业特定计价器的 {@code @Primary} 实现覆盖。
 */
public interface PricingCalculator {

    /**
     * 计算报价单货值小计、折扣后货值、含运保总金额及是否触发审批红线。
     *
     * @param input 计价输入上下文
     * @return 计价结论
     */
    PricingCalculationResult calculate(PricingCalculationInput input);
}

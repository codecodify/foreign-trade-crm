package com.codecodify.crm.core.modules.order.contract.domain.model;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.util.Locale;

/**
 * 外贸销售订单支持的国际贸易术语（Incoterms 2020）枚举。
 */
public enum OrderIncoterm {

    EXW,
    FCA,
    FOB,
    CFR,
    CIF,
    DAP,
    DDP;

    public static OrderIncoterm fromCode(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidParameterException("贸易术语 incoterm 不能为空");
        }
        return switch (raw.trim().toUpperCase(Locale.ROOT)) {
            case "EXW" -> EXW;
            case "FCA" -> FCA;
            case "FOB" -> FOB;
            case "CFR" -> CFR;
            case "CIF" -> CIF;
            case "DAP" -> DAP;
            case "DDP" -> DDP;
            default -> throw new InvalidParameterException("不支持的外贸贸易术语：" + raw);
        };
    }

    public static OrderIncoterm fromCodeOrDefault(String raw) {
        return (raw == null || raw.isBlank()) ? FOB : fromCode(raw);
    }
}

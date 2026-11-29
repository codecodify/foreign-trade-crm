package com.codecodify.crm.core.modules.quotation.quote.domain.model;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.util.Locale;

/**
 * 国际贸易术语（Incoterms）枚举：
 * 支持 EXW、FCA、FOB（默认）、CFR、CIF、DAP、DDP。
 */
public enum TradeIncoterm {

    EXW,
    FCA,
    FOB,
    CFR,
    CIF,
    DAP,
    DDP;

    public static TradeIncoterm fromCodeOrDefault(String raw) {
        if (raw == null || raw.isBlank()) {
            return FOB;
        }
        return switch (raw.trim().toUpperCase(Locale.ROOT)) {
            case "EXW" -> EXW;
            case "FCA" -> FCA;
            case "FOB" -> FOB;
            case "CFR" -> CFR;
            case "CIF" -> CIF;
            case "DAP" -> DAP;
            case "DDP" -> DDP;
            default -> throw new InvalidParameterException(
                    "incoterm 非法，仅支持 EXW、FCA、FOB、CFR、CIF、DAP、DDP");
        };
    }
}

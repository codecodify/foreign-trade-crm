package com.codecodify.crm.core.modules.inquiry.api.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.util.Locale;

/**
 * 外贸询盘分级枚举：
 * <ul>
 *     <li>{@link #A} - 高意向询盘（含明确公司/网址、产品分类及采购需求）</li>
 *     <li>{@link #B} - 普通有效询盘</li>
 *     <li>{@link #C} - 信息不完整待核实询盘</li>
 *     <li>{@link #SPAM} - 疑似垃圾或推销广告询盘</li>
 * </ul>
 */
public enum InquiryGrade {

    A,
    B,
    C,
    SPAM;

    public static InquiryGrade fromCode(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidParameterException("grade 不能为空");
        }
        return switch (raw.trim().toUpperCase(Locale.ROOT)) {
            case "A" -> A;
            case "B" -> B;
            case "C" -> C;
            case "SPAM" -> SPAM;
            default -> throw new InvalidParameterException("grade 非法，仅支持 A、B、C、SPAM");
        };
    }
}

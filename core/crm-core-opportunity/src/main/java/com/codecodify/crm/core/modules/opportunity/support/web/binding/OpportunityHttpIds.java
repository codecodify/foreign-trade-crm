package com.codecodify.crm.core.modules.opportunity.support.web.binding;

import com.codecodify.crm.core.common.error.InvalidParameterException;
import tools.jackson.databind.JsonNode;

import java.math.BigInteger;

/**
 * Opportunity Web 层雪花 ID 字符串与整数参数解析工具。
 */
public final class OpportunityHttpIds {

    private static final BigInteger MIN_LONG = BigInteger.valueOf(Long.MIN_VALUE);
    private static final BigInteger MAX_LONG = BigInteger.valueOf(Long.MAX_VALUE);

    private OpportunityHttpIds() {
    }

    public static long parse(JsonNode node, String field) {
        if (node == null || node.isNull()) {
            throw new InvalidParameterException(field + " 不能为空");
        }
        if (node.isIntegralNumber()) {
            BigInteger value = node.bigIntegerValue();
            if (value.compareTo(MIN_LONG) < 0 || value.compareTo(MAX_LONG) > 0) {
                throw new InvalidParameterException(field + " 超出 64 位整数范围");
            }
            return value.longValueExact();
        }
        if (node.isTextual()) {
            return parseText(node.asString(), field);
        }
        throw new InvalidParameterException(field + " 必须是 64 位整数或数字字符串");
    }

    public static long parsePositive(String raw, String field) {
        long id = parseText(raw, field);
        if (id <= 0L) {
            throw new InvalidParameterException(field + " 必须大于 0");
        }
        return id;
    }

    public static Long parseOptionalPositive(String raw, String field) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return parsePositive(raw, field);
    }

    public static long parseText(String raw, String field) {
        if (raw == null) {
            throw new InvalidParameterException(field + " 不能为空");
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            throw new InvalidParameterException(field + " 不能为空");
        }
        try {
            return Long.parseLong(trimmed);
        } catch (NumberFormatException _) {
            throw new InvalidParameterException(field + " 必须是合法的 64 位整数");
        }
    }
}

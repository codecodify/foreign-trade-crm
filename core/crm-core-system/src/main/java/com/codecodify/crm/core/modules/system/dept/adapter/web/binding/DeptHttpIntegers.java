package com.codecodify.crm.core.modules.system.dept.adapter.web.binding;

import tools.jackson.databind.JsonNode;

/** 部门创建和更新共用的有符号 32 位 JSON 整数规则，不进行类型强转。 */
final class DeptHttpIntegers {

    private DeptHttpIntegers() {
    }

    /** 只接受范围内的 JSON 整数，拒绝小数、指数、字符串和溢出。 */
    static int parse(JsonNode node, String field) {
        if (node != null && node.isIntegralNumber() && node.canConvertToInt()) {
            return node.asInt();
        }
        throw new IllegalArgumentException(field + " 必须是整数");
    }
}

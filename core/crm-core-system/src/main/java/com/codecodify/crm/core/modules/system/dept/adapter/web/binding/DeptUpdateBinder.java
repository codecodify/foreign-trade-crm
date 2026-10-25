package com.codecodify.crm.core.modules.system.dept.adapter.web.binding;

import com.codecodify.crm.core.modules.system.dept.application.dto.DeptUpdateCommand;
import com.codecodify.crm.core.modules.system.dept.application.dto.FieldChange;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * 将 PUT /update 的原始 JSON 绑定为更新命令，保留字段三态：
 * 缺失 = 不修改、显式 null = 清空可空字段、非空 = 赋新值。
 * 可空性由 DeptUpdateCommand 统一校验；不可空字段显式 null 在构造命令时拒绝。
 */
@Component
public class DeptUpdateBinder {

    /** 绑定更新请求为更新命令，保留字段三态。 */
    public DeptUpdateCommand bind(ObjectNode body) {
        return new DeptUpdateCommand(
                requireLong(body, "id"),
                stringChange(body, "name"),
                longChange(body, "parentId"),
                longChange(body, "leaderUserId"),
                intChange(body, "sort"),
                intChange(body, "status"));
    }

    /** 读取必填 ID 字段，缺失或 null 时报错。 */
    private long requireLong(ObjectNode body, String field) {
        JsonNode node = body.get(field);
        if (node == null || node.isNull()) {
            throw new IllegalArgumentException(field + " 不能为空");
        }
        return DeptHttpIds.parse(node, field);
    }

    /** 解析字符串字段的三态变更，可空性由命令校验。 */
    private FieldChange<String> stringChange(ObjectNode body, String field) {
        JsonNode node = body.get(field);
        if (node == null) {
            return FieldChange.absent();
        }
        if (node.isNull()) {
            return FieldChange.of(null);
        }
        if (!node.isTextual()) {
            throw new IllegalArgumentException(field + " 必须是字符串");
        }
        return FieldChange.of(node.asText());
    }

    /** 解析 long 字段的三态变更，可空性由命令校验。 */
    private FieldChange<Long> longChange(ObjectNode body, String field) {
        JsonNode node = body.get(field);
        if (node == null) {
            return FieldChange.absent();
        }
        if (node.isNull()) {
            return FieldChange.of(null);
        }
        return FieldChange.of(DeptHttpIds.parse(node, field));
    }

    /** 解析 int 字段的三态变更，非空值与创建请求共用严格整数规则。 */
    private FieldChange<Integer> intChange(ObjectNode body, String field) {
        JsonNode node = body.get(field);
        if (node == null) {
            return FieldChange.absent();
        }
        if (node.isNull()) {
            return FieldChange.of(null);
        }
        return FieldChange.of(DeptHttpIntegers.parse(node, field));
    }
}

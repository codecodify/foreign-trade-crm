package com.codecodify.crm.core.modules.system.user.adapter.web.binding;

import com.codecodify.crm.core.modules.system.user.application.dto.FieldChange;
import com.codecodify.crm.core.modules.system.user.application.dto.UserUpdateCommand;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

import java.time.LocalTime;

/**
 * 将 PUT /update 的原始 JSON 绑定为更新命令，保留字段三态：
 * 缺失 = 不修改、显式 null = 清空可空字段、非空 = 赋新值。
 * 可空性与工作时间成对规则由 UserUpdateCommand 统一校验；
 * 本绑定器只负责类型与 HH:mm[:ss] 时刻格式。
 */
@Component
public class UserUpdateBinder {

    /** 绑定更新请求为更新命令，保留字段三态。 */
    public UserUpdateCommand bind(ObjectNode body) {
        return new UserUpdateCommand(
                requireLong(body, "id"),
                stringChange(body, "nickname"),
                longChange(body, "deptId"),
                stringChange(body, "email"),
                stringChange(body, "mobile"),
                localTimeChange(body, "workStartTime"),
                localTimeChange(body, "workEndTime"),
                stringChange(body, "remark"));
    }

    /** 读取必填 ID 字段，缺失或 null 时报错。 */
    private long requireLong(ObjectNode body, String field) {
        JsonNode node = body.get(field);
        if (node == null || node.isNull()) {
            throw new IllegalArgumentException(field + " 不能为空");
        }
        return UserHttpIds.parse(node, field);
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
        return FieldChange.of(UserHttpIds.parse(node, field));
    }

    /** 解析个人工作时间字段的三态变更；非空值接受 HH:mm 或 HH:mm:ss。 */
    private FieldChange<LocalTime> localTimeChange(ObjectNode body, String field) {
        JsonNode node = body.get(field);
        if (node == null) {
            return FieldChange.absent();
        }
        if (node.isNull()) {
            return FieldChange.of(null);
        }
        if (!node.isTextual()) {
            throw new IllegalArgumentException(field + " 必须是 HH:mm 字符串");
        }
        return FieldChange.of(UserHttpTimes.parseText(node.asText(), field));
    }
}

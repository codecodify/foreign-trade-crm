package com.codecodify.crm.core.modules.system.support.web.binding;

import com.codecodify.crm.core.common.error.InvalidParameterException;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ValueDeserializer;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * 正整数 ID 集合反序列化：接受十进制字符串或整数 JSON 数组，
 * 拒绝 0、负数、重复项、null 元素以及超过 256 个元素。
 */
public final class StrictPositiveIdSetDeserializer extends ValueDeserializer<Set<Long>> {

    private static final int MAX_SIZE = 256;

    @Override
    public Set<Long> deserialize(JsonParser parser, DeserializationContext context) {
        JsonNode node = context.readTree(parser);
        if (node == null || !node.isArray()) {
            return context.reportInputMismatch(Set.class, "必须是 ID 数组");
        }
        Set<Long> ids = new LinkedHashSet<>();
        for (JsonNode element : node) {
            long id;
            try {
                id = HttpIds.parse(element, "ID");
            } catch (InvalidParameterException exception) {
                return context.reportInputMismatch(Set.class, "ID 必须是非负十进制 long 整数");
            }
            if (id <= 0) {
                return context.reportInputMismatch(Set.class, "ID 必须大于 0");
            }
            if (!ids.add(id)) {
                return context.reportInputMismatch(Set.class, "ID 不允许重复");
            }
        }
        if (ids.size() > MAX_SIZE) {
            return context.reportInputMismatch(Set.class, "ID 最多 " + MAX_SIZE + " 个");
        }
        return ids;
    }
}

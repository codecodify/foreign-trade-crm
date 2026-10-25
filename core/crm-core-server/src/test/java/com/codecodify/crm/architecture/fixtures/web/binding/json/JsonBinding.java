package com.codecodify.crm.architecture.fixtures.web.binding.json;

import tools.jackson.databind.JsonNode;

/** 仅用于验证绑定子包的技术依赖。 */
public final class JsonBinding {
    public JsonNode read(JsonNode node) {
        return node;
    }
}

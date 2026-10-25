package com.codecodify.crm.architecture.fixtures.web.request.importing;

import java.util.List;

/** 仅用于验证用例子包与嵌套输入类型。 */
public record ImportRequest(List<Item> items) {
    public record Item(String value) {
    }
}

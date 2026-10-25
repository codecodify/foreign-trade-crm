package com.codecodify.crm.architecture.fixtures.web.response.exporting;

import java.util.List;

/** 仅用于验证用例子包与嵌套输出类型。 */
public record ExportResponse(ExportFormat format, List<Row> rows) {
    public record Row(String value) {
    }
}

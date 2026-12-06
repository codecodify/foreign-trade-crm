package com.codecodify.crm.core.common.csv;

import com.codecodify.crm.core.common.error.InvalidParameterException;
import org.junit.jupiter.api.Test;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CsvTableParserTest {

    @Test
    void parsesUtf8BomAndRfc4180QuotedMultilineFields() {
        String csv = "客户名称,网站,备注\r\n"
                + "\"Acme Solar, GmbH\",https://acme.de,\"第一行\n第二\"\"重要\"\"行\"\r\n"
                + "\r\n"
                + "Nordic Wind,https://nordic.dk,普通备注\r\n";

        byte[] bomBytes = CsvTableParser.toUtf8BomBytes(csv);
        CsvTable table = CsvTableParser.parse(bomBytes);

        assertThat(table.headers()).containsExactly("客户名称", "网站", "备注");
        assertThat(table.rows()).hasSize(2);

        CsvRow first = table.rows().get(0);
        assertThat(first.rowNo()).isEqualTo(1);
        assertThat(first.get("客户名称")).isEqualTo("Acme Solar, GmbH");
        assertThat(first.get("备注")).isEqualTo("第一行\n第二\"重要\"行");

        CsvRow second = table.rows().get(1);
        assertThat(second.rowNo()).isEqualTo(2);
        assertThat(second.get("客户名称")).isEqualTo("Nordic Wind");
    }

    @Test
    void parsesPlainUtf8AndFallsBackToGb18030() {
        String csv = "客户名称,国家/地区\n华东光伏工厂,CN\n";

        CsvTable utf8Table = CsvTableParser.parse(csv.getBytes(StandardCharsets.UTF_8));
        assertThat(utf8Table.rows().getFirst().get("客户名称")).isEqualTo("华东光伏工厂");

        CsvTable gbkTable = CsvTableParser.parse(csv.getBytes(Charset.forName("GB18030")));
        assertThat(gbkTable.rows().getFirst().get("客户名称")).isEqualTo("华东光伏工厂");
        assertThat(gbkTable.rows().getFirst().get("国家/地区")).isEqualTo("CN");
    }

    @Test
    void rejectsOversizedOrExcessRowsAndUnclosedQuotes() {
        assertThatThrownBy(() -> CsvTableParser.parse(new byte[0]))
                .isInstanceOf(InvalidParameterException.class);

        String twoRows = "col1\nval1\nval2\n";
        assertThatThrownBy(() -> CsvTableParser.parse(twoRows.getBytes(StandardCharsets.UTF_8), 1, 1024))
                .isInstanceOf(InvalidParameterException.class)
                .hasMessageContaining("不能超过 1 行");

        assertThatThrownBy(() -> CsvTableParser.parse(twoRows.getBytes(StandardCharsets.UTF_8), 10, 5))
                .isInstanceOf(InvalidParameterException.class);

        String unclosed = "col1\n\"unclosed\n";
        assertThatThrownBy(() -> CsvTableParser.parse(unclosed.getBytes(StandardCharsets.UTF_8)))
                .isInstanceOf(InvalidParameterException.class)
                .hasMessageContaining("引号未闭合");
    }
}

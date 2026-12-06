package com.codecodify.crm.core.common.csv;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 纯 Java RFC 4180 CSV 解析与 UTF-8 BOM 导出工具：
 * <ul>
 *     <li>导出模板时自动附带 UTF-8 BOM（{@code \uFEFF}），便于 Windows Excel 直接双击打开不乱码；</li>
 *     <li>解析导入字节流时优先按严格 UTF-8 解码（兼容可选 BOM），遇非法 UTF-8 字节序列自动改用 GB18030 解码；</li>
 *     <li>完整支持双引号转义（{@code ""}）、单元格内逗号与换行符，并强制校验字节大小与最大数据行数。</li>
 * </ul>
 */
public final class CsvTableParser {

    public static final String UTF8_BOM = "\uFEFF";
    public static final int DEFAULT_MAX_BYTES = 2 * 1024 * 1024;
    public static final int DEFAULT_MAX_ROWS = 500;

    private static final Charset GB18030 = Charset.forName("GB18030");

    private CsvTableParser() {
    }

    /** 将 CSV 文本编码为带 UTF-8 BOM 标记的字节数组，避免 Excel 打开中文乱码。 */
    public static byte[] toUtf8BomBytes(String csvContent) {
        if (csvContent == null) {
            return new byte[0];
        }
        String withBom = csvContent.startsWith(UTF8_BOM) ? csvContent : UTF8_BOM + csvContent;
        return withBom.getBytes(StandardCharsets.UTF_8);
    }

    /** 使用默认大小（2MB）和行数上限（500 行）解析 CSV 字节流。 */
    public static CsvTable parse(byte[] rawBytes) {
        return parse(rawBytes, DEFAULT_MAX_ROWS, DEFAULT_MAX_BYTES);
    }

    /** 解析 CSV 字节流并强制校验体积上限与最大数据行数。 */
    public static CsvTable parse(byte[] rawBytes, int maxRows, int maxBytes) {
        if (rawBytes == null || rawBytes.length == 0) {
            throw new InvalidParameterException("上传的 CSV 文件不能为空");
        }
        if (maxBytes <= 0 || maxRows <= 0) {
            throw new InvalidParameterException("CSV 解析阈值必须大于 0");
        }
        if (rawBytes.length > maxBytes) {
            throw new InvalidParameterException("CSV 文件大小不能超过 " + (maxBytes / (1024 * 1024)) + " MB");
        }

        String text = decodeCsvBytes(rawBytes);
        List<List<String>> records = parseRecords(text);
        if (records.isEmpty()) {
            throw new InvalidParameterException("CSV 文件缺少表头行");
        }

        List<String> rawHeaders = records.getFirst();
        List<String> headers = new ArrayList<>(rawHeaders.size());
        for (int i = 0; i < rawHeaders.size(); i++) {
            String header = rawHeaders.get(i) == null ? "" : rawHeaders.get(i).trim();
            if (i == 0 && header.startsWith(UTF8_BOM)) {
                header = header.substring(1).trim();
            }
            headers.add(header);
        }
        if (headers.isEmpty() || headers.stream().allMatch(String::isEmpty)) {
            throw new InvalidParameterException("CSV 表头行不能为空");
        }

        List<CsvRow> rows = new ArrayList<>();
        int dataRowNo = 0;
        for (int i = 1; i < records.size(); i++) {
            List<String> values = records.get(i);
            if (isAllBlank(values)) {
                continue;
            }
            dataRowNo++;
            if (dataRowNo > maxRows) {
                throw new InvalidParameterException("单次导入数据行不能超过 " + maxRows + " 行");
            }
            Map<String, String> cellMap = new LinkedHashMap<>();
            for (int col = 0; col < headers.size(); col++) {
                String header = headers.get(col);
                if (header.isEmpty()) {
                    continue;
                }
                String value = col < values.size() && values.get(col) != null ? values.get(col).trim() : "";
                cellMap.put(header, value);
            }
            rows.add(new CsvRow(dataRowNo, cellMap));
        }

        if (rows.isEmpty()) {
            throw new InvalidParameterException("CSV 文件未包含任何可导入的数据行");
        }
        return new CsvTable(headers, rows);
    }

    /** 按严格 UTF-8（去可选 BOM）解码，遇非法字节序列自动回退 GB18030。 */
    static String decodeCsvBytes(byte[] rawBytes) {
        int offset = 0;
        if (rawBytes.length >= 3
                && (rawBytes[0] & 0xFF) == 0xEF
                && (rawBytes[1] & 0xFF) == 0xBB
                && (rawBytes[2] & 0xFF) == 0xBF) {
            offset = 3;
        }
        try {
            String decoded = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(rawBytes, offset, rawBytes.length - offset))
                    .toString();
            return stripLeadingBom(decoded);
        } catch (CharacterCodingException _) {
            String decoded = new String(rawBytes, GB18030);
            return stripLeadingBom(decoded);
        }
    }

    private static String stripLeadingBom(String value) {
        return value.startsWith(UTF8_BOM) ? value.substring(1) : value;
    }

    private static boolean isAllBlank(List<String> values) {
        for (String val : values) {
            if (val != null && !val.trim().isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private static List<List<String>> parseRecords(String text) {
        List<List<String>> records = new ArrayList<>();
        List<String> currentRow = new ArrayList<>();
        StringBuilder currentCell = new StringBuilder();
        boolean inQuotes = false;
        boolean cellStartedWithQuote = false;
        int len = text.length();

        for (int i = 0; i < len; i++) {
            char ch = text.charAt(i);
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < len && text.charAt(i + 1) == '"') {
                        currentCell.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    currentCell.append(ch);
                }
                continue;
            }

            if (ch == '"' && currentCell.isEmpty() && !cellStartedWithQuote) {
                inQuotes = true;
                cellStartedWithQuote = true;
            } else if (ch == ',') {
                currentRow.add(currentCell.toString());
                currentCell.setLength(0);
                cellStartedWithQuote = false;
            } else if (ch == '\r') {
                if (i + 1 < len && text.charAt(i + 1) == '\n') {
                    i++;
                }
                currentRow.add(currentCell.toString());
                records.add(currentRow);
                currentRow = new ArrayList<>();
                currentCell.setLength(0);
                cellStartedWithQuote = false;
            } else if (ch == '\n') {
                currentRow.add(currentCell.toString());
                records.add(currentRow);
                currentRow = new ArrayList<>();
                currentCell.setLength(0);
                cellStartedWithQuote = false;
            } else {
                currentCell.append(ch);
            }
        }

        if (inQuotes) {
            throw new InvalidParameterException("CSV 引号未闭合，请检查引号转义格式");
        }
        if (!currentCell.isEmpty() || !currentRow.isEmpty()) {
            currentRow.add(currentCell.toString());
            records.add(currentRow);
        }
        return records;
    }
}

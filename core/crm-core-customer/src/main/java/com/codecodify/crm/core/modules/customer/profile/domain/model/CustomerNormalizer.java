package com.codecodify.crm.core.modules.customer.profile.domain.model;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * 客户公司名、网址域名、邮箱、电话/WhatsApp 与标签的纯 Java 规范化计算工具。
 */
public final class CustomerNormalizer {

    private static final int MAX_NORMALIZED_NAME_LENGTH = 128;
    private static final int MAX_DOMAIN_LENGTH = 128;
    private static final int MAX_PHONE_LENGTH = 32;

    /** 按词长优先排列的常见公司组织形式后缀（已在去标点后以单空格分隔）。 */
    private static final List<String> COMPANY_SUFFIXES = List.of(
            "company limited",
            "co ltd",
            "pty ltd",
            "pte ltd",
            "incorporated",
            "corporation",
            "limited",
            "gmbh",
            "corp",
            "ltd",
            "inc",
            "llc",
            "plc",
            "srl",
            "bv",
            "nv",
            "sa",
            "ag",
            "kg",
            "co"
    );

    private CustomerNormalizer() {
    }

    /**
     * 规范化客户公司名：NFKC 归一化、转小写、去除标点符号、折叠连续空白，并循环剥离尾部组织形式后缀；
     * 若剥离后缀后为空，则保留剥离前的规范化文本。
     */
    public static String normalizeCompanyName(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String nfkc = Normalizer.normalize(raw, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
        StringBuilder cleaned = new StringBuilder(nfkc.length());
        for (int i = 0; i < nfkc.length(); i++) {
            char ch = nfkc.charAt(i);
            if (Character.isLetterOrDigit(ch)) {
                cleaned.append(ch);
            } else {
                cleaned.append(' ');
            }
        }
        String collapsed = collapseSpaces(cleaned.toString());
        if (collapsed.isEmpty()) {
            String fallback = collapseSpaces(nfkc);
            return truncate(fallback, MAX_NORMALIZED_NAME_LENGTH);
        }
        String stripped = stripCompanySuffixes(collapsed);
        String result = stripped.isEmpty() ? collapsed : stripped;
        return truncate(result, MAX_NORMALIZED_NAME_LENGTH);
    }

    private static String stripCompanySuffixes(String text) {
        String current = text;
        boolean changed = true;
        while (changed) {
            changed = false;
            for (String suffix : COMPANY_SUFFIXES) {
                if (current.equals(suffix)) {
                    // 仅剩后缀词本身时不再剥离，防止公司名退化为空串
                    break;
                }
                String tail = " " + suffix;
                if (current.endsWith(tail)) {
                    String candidate = current.substring(0, current.length() - tail.length()).trim();
                    if (!candidate.isEmpty()) {
                        current = candidate;
                        changed = true;
                        break;
                    }
                }
            }
        }
        return current;
    }

    /**
     * 从公司网址或域名字符串中提取规范化主域名（去掉 http(s)://、www.、端口、路径与查询参数，转小写）。
     * 若输入为空或不包含有效点分域名结构，返回 null。
     */
    public static String extractDomain(String websiteOrDomain) {
        if (websiteOrDomain == null || websiteOrDomain.isBlank()) {
            return null;
        }
        String host = switch (websiteOrDomain.trim().toLowerCase(Locale.ROOT)) {
            case String s when s.startsWith("http://") -> s.substring("http://".length());
            case String s when s.startsWith("https://") -> s.substring("https://".length());
            case String s when s.startsWith("//") -> s.substring(2);
            case String s -> s;
        };
        int slash = indexOfAny(host, '/', '?', '#');
        if (slash >= 0) {
            host = host.substring(0, slash);
        }
        int at = host.lastIndexOf('@');
        if (at >= 0) {
            host = host.substring(at + 1);
        }
        int colon = host.indexOf(':');
        if (colon >= 0) {
            host = host.substring(0, colon);
        }
        host = trimDots(host.trim());
        while (host.startsWith("www.")) {
            host = trimDots(host.substring(4));
        }
        if (host.isEmpty() || host.length() > MAX_DOMAIN_LENGTH || !host.contains(".")) {
            return null;
        }
        for (int i = 0; i < host.length(); i++) {
            char ch = host.charAt(i);
            if (!(Character.isLetterOrDigit(ch) || ch == '.' || ch == '-')) {
                return null;
            }
        }
        return host;
    }

    /** 规范化邮箱地址：去首尾空白并转小写；为空时返回 null。 */
    public static String normalizeEmail(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return raw.trim().toLowerCase(Locale.ROOT);
    }

    /**
     * 提取联系人邮箱中的企业专属域名；
     * 若邮箱为空、不含合法域名或属于 {@link PublicEmailDomains} 公共邮箱，则返回 null。
     */
    public static String extractEnterpriseEmailDomain(String email) {
        String normalized = normalizeEmail(email);
        if (normalized == null) {
            return null;
        }
        int at = normalized.lastIndexOf('@');
        if (at <= 0 || at == normalized.length() - 1) {
            return null;
        }
        String domain = extractDomain(normalized.substring(at + 1));
        if (domain == null || PublicEmailDomains.isPublic(domain)) {
            return null;
        }
        return domain;
    }

    /**
     * 规范化电话或 WhatsApp 号码：去除空格、横线、括号与点号，前导 00 统一替换为 +，
     * 仅保留可选前导 + 与数字字符；无有效数字时返回 null。
     */
    public static String normalizePhone(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        StringBuilder sb = new StringBuilder(trimmed.length());
        int digitCount = 0;
        for (int i = 0; i < trimmed.length(); i++) {
            char ch = trimmed.charAt(i);
            if (ch == '+' && sb.isEmpty()) {
                sb.append('+');
            } else if (ch >= '0' && ch <= '9') {
                sb.append(ch);
                digitCount++;
            }
        }
        if (digitCount == 0) {
            return null;
        }
        String normalized = sb.toString();
        if (normalized.startsWith("00") && normalized.length() > 2) {
            normalized = "+" + normalized.substring(2);
        }
        return truncate(normalized, MAX_PHONE_LENGTH);
    }

    /** 规范化逗号分隔标签：支持中英文逗号切分、去首尾空白、保序去重；无有效标签时返回 null。 */
    public static String normalizeTags(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        var distinct = Arrays.stream(raw.split("[,，]"))
                .map(String::trim)
                .filter(item -> !item.isEmpty())
                .collect(Collectors.toCollection(LinkedHashSet::new));
        return distinct.isEmpty() ? null : String.join(",", distinct);
    }

    private static String collapseSpaces(String input) {
        StringBuilder sb = new StringBuilder(input.length());
        boolean lastSpace = true;
        for (int i = 0; i < input.length(); i++) {
            char ch = input.charAt(i);
            if (Character.isWhitespace(ch)) {
                if (!lastSpace) {
                    sb.append(' ');
                    lastSpace = true;
                }
            } else {
                sb.append(ch);
                lastSpace = false;
            }
        }
        int len = sb.length();
        if (len > 0 && sb.charAt(len - 1) == ' ') {
            sb.setLength(len - 1);
        }
        return sb.toString();
    }

    private static int indexOfAny(String s, char c1, char c2, char c3) {
        int min = -1;
        for (char c : new char[]{c1, c2, c3}) {
            int idx = s.indexOf(c);
            if (idx >= 0 && (min < 0 || idx < min)) {
                min = idx;
            }
        }
        return min;
    }

    private static String trimDots(String s) {
        int start = 0;
        int end = s.length();
        while (start < end && s.charAt(start) == '.') {
            start++;
        }
        while (end > start && s.charAt(end - 1) == '.') {
            end--;
        }
        return s.substring(start, end);
    }

    private static String truncate(String s, int maxLen) {
        if (s == null || s.length() <= maxLen) {
            return s;
        }
        return s.substring(0, maxLen).trim();
    }
}

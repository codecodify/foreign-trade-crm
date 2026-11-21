package com.codecodify.crm.core.modules.customer.profile.application;

import com.codecodify.crm.core.modules.customer.profile.application.dto.ContactView;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerView;
import com.codecodify.crm.core.modules.system.api.sensitive.MaskingMode;
import com.codecodify.crm.core.modules.system.api.sensitive.SensitiveFormatter;
import com.codecodify.crm.core.modules.system.api.sensitive.SensitiveType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * 客户与主联系人 CSV 脱敏导出构建器（包内可见）：
 * 负责将筛选范围内的客户与主联系人组装为 RFC 4180 CSV 文本，强制调用 {@link SensitiveFormatter}
 * 按 {@link MaskingMode#ALWAYS_MASKED} 打码敏感联系方式，并防御电子表格公式注入。
 */
@Component
@RequiredArgsConstructor
final class CustomerCsvExporter {

    private static final String PERM_CONTACT_PLAIN = "customer:contact:plain";
    private static final String CSV_HEADER =
            "客户ID,客户名称,网站,国家/地区,客户等级,客户阶段,客户来源,标签,负责人ID,是否成交,主联系人,主联系人邮箱,主联系人电话,主联系人WhatsApp\n";

    private final SensitiveFormatter sensitiveFormatter;

    String export(List<CustomerView> customers, Map<Long, ContactView> primariesByCustomerId) {
        StringBuilder csv = new StringBuilder(256 + customers.size() * 128);
        csv.append(CSV_HEADER);
        for (CustomerView customer : customers) {
            ContactView primary = primariesByCustomerId.get(customer.id());
            String contactName = primary == null ? null : primary.name();
            String maskedEmail = formatMasked(SensitiveType.EMAIL, primary == null ? null : primary.email());
            String maskedMobile = formatMasked(SensitiveType.MOBILE, primary == null ? null : primary.mobile());
            String maskedWhatsapp = formatMasked(SensitiveType.WHATSAPP, primary == null ? null : primary.whatsapp());

            appendCell(csv, Long.toString(customer.id()), false);
            appendCell(csv, customer.name(), true);
            appendCell(csv, customer.website(), true);
            appendCell(csv, customer.countryCode(), true);
            appendCell(csv, customer.level(), true);
            appendCell(csv, customer.stage(), true);
            appendCell(csv, customer.source(), true);
            appendCell(csv, customer.tags(), true);
            appendCell(csv, customer.ownerUserId() == null ? null : Long.toString(customer.ownerUserId()), true);
            appendCell(csv, Boolean.toString(customer.dealStatus()), true);
            appendCell(csv, contactName, true);
            appendCell(csv, maskedEmail, true);
            appendCell(csv, maskedMobile, true);
            appendCell(csv, maskedWhatsapp, true);
            csv.append('\n');
        }
        return csv.toString();
    }

    private String formatMasked(SensitiveType type, String rawValue) {
        if (rawValue == null) {
            return null;
        }
        return sensitiveFormatter.format(type, rawValue, MaskingMode.ALWAYS_MASKED, PERM_CONTACT_PLAIN);
    }

    private static void appendCell(StringBuilder sb, String value, boolean prependComma) {
        if (prependComma) {
            sb.append(',');
        }
        if (value == null || value.isEmpty()) {
            return;
        }
        String safe = switch (value.charAt(0)) {
            case '=', '-', '@' -> "'" + value;
            case '+' -> isMaskedPhone(value) ? value : "'" + value;
            default -> value;
        };
        boolean needsQuotes = safe.indexOf(',') >= 0 || safe.indexOf('"') >= 0
                || safe.indexOf('\n') >= 0 || safe.indexOf('\r') >= 0;
        if (!needsQuotes) {
            sb.append(safe);
            return;
        }
        sb.append('"');
        for (int i = 0; i < safe.length(); i++) {
            char ch = safe.charAt(i);
            if (ch == '"') {
                sb.append("\"\"");
            } else {
                sb.append(ch);
            }
        }
        sb.append('"');
    }

    private static boolean isMaskedPhone(String text) {
        for (int i = 1; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (!(Character.isDigit(ch) || ch == '*' || ch == ' ' || ch == '-')) {
                return false;
            }
        }
        return true;
    }
}

package com.codecodify.crm.core.modules.mail.mailbox.domain.model;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.mail.MailErrorCodes;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 邮件地址与标题合规校验规则：仅允许单封人工收发、禁止邮箱头换行注入与群发格式。
 */
public final class MailAddressPolicy {

    public static final int MAX_SUBJECT_LENGTH = 500;
    public static final int MAX_CC_COUNT = 5;
    private static final int MAX_EMAIL_LENGTH = 255;

    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+@[A-Za-z0-9-]+(?:\\.[A-Za-z0-9-]+)+$");

    private MailAddressPolicy() {
    }

    /** 校验绑定邮箱地址或单收件人邮箱并返回规范化小写地址。 */
    public static String normalizeAccountEmail(String raw) {
        String trimmed = stripAndCheckHeaderChars(raw, "emailAddress", false);
        if (trimmed == null || !EMAIL_PATTERN.matcher(trimmed).matches()) {
            throw new InvalidParameterException("邮箱地址格式不正确");
        }
        return trimmed.toLowerCase(Locale.ROOT);
    }

    /** 校验发信单收件人（禁止逗号、分号或多地址群发）。 */
    public static String normalizeSingleRecipient(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new BusinessException(MailErrorCodes.MAIL_RECIPIENT_INVALID);
        }
        String trimmed = raw.trim();
        if (trimmed.length() > MAX_EMAIL_LENGTH
                || containsControlOrNewline(trimmed)
                || trimmed.indexOf(',') >= 0
                || trimmed.indexOf(';') >= 0
                || !EMAIL_PATTERN.matcher(trimmed).matches()) {
            throw new BusinessException(MailErrorCodes.MAIL_RECIPIENT_INVALID);
        }
        return trimmed.toLowerCase(Locale.ROOT);
    }

    /** 校验并去重抄送邮箱列表（单封最多 5 个，且自动排除与主收件人重复的地址）。 */
    public static List<String> normalizeCcRecipients(List<String> rawList, String primaryTo) {
        if (rawList == null || rawList.isEmpty()) {
            return List.of();
        }
        String normalizedPrimary = primaryTo == null ? "" : primaryTo.trim().toLowerCase(Locale.ROOT);
        Set<String> unique = new LinkedHashSet<>();
        for (String item : rawList) {
            if (item == null || item.isBlank()) {
                continue;
            }
            String normalized = normalizeSingleRecipient(item);
            if (!normalized.equals(normalizedPrimary)) {
                unique.add(normalized);
            }
        }
        if (unique.size() > MAX_CC_COUNT) {
            throw new BusinessException(MailErrorCodes.MAIL_RECIPIENT_INVALID);
        }
        return List.copyOf(new ArrayList<>(unique));
    }

    /** 校验并规范化邮件主题，禁止 CR/LF 注入并限制长度。 */
    public static String normalizeSubject(String raw) {
        String trimmed = stripAndCheckHeaderChars(raw, "subject", false);
        if (trimmed == null) {
            throw new InvalidParameterException("邮件主题不能为空");
        }
        if (trimmed.length() > MAX_SUBJECT_LENGTH) {
            throw new InvalidParameterException("邮件主题长度不能超过 " + MAX_SUBJECT_LENGTH + " 个字符");
        }
        return trimmed;
    }

    /** 校验并规范化发件人显示名或回复头等单行头部字符串，禁止 CR/LF。 */
    public static String normalizeOptionalHeaderText(String raw, String field, int maxLength) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (containsControlOrNewline(trimmed)) {
            throw new InvalidParameterException(field + " 不能包含换行或控制字符");
        }
        if (trimmed.length() > maxLength) {
            throw new InvalidParameterException(field + " 长度不能超过 " + maxLength + " 个字符");
        }
        return trimmed;
    }

    private static String stripAndCheckHeaderChars(String raw, String field, boolean allowEmpty) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            return allowEmpty ? "" : null;
        }
        if (containsControlOrNewline(trimmed)) {
            throw new InvalidParameterException(field + " 不能包含换行或控制字符");
        }
        return trimmed;
    }

    private static boolean containsControlOrNewline(String value) {
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            if (ch == '\r' || ch == '\n' || Character.isISOControl(ch)) {
                return true;
            }
        }
        return false;
    }
}

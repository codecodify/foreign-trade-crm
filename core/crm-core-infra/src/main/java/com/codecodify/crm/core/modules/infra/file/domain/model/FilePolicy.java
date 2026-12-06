package com.codecodify.crm.core.modules.infra.file.domain.model;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.infra.InfraErrorCodes;

import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 本地文件上传安全校验规则与扩展名/MIME 白名单（纯 Java 值规则）。
 */
public final class FilePolicy {

    public static final String COMPANY_LOGO_BIZ_TYPE = "company_logo";
    public static final long MAX_COMPANY_LOGO_BYTES = 2L * 1024L * 1024L;
    public static final int MAX_ORIGINAL_NAME_LEN = 255;

    private static final Set<String> IMAGE_EXTENSIONS = Set.of("png", "jpg", "jpeg", "webp");

    private static final Map<String, String> SAFE_CONTENT_TYPES = Map.ofEntries(
            Map.entry("pdf", "application/pdf"),
            Map.entry("doc", "application/msword"),
            Map.entry("docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document"),
            Map.entry("xls", "application/vnd.ms-excel"),
            Map.entry("xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
            Map.entry("ppt", "application/vnd.ms-powerpoint"),
            Map.entry("pptx", "application/vnd.openxmlformats-officedocument.presentationml.presentation"),
            Map.entry("csv", "text/csv; charset=utf-8"),
            Map.entry("txt", "text/plain; charset=utf-8"),
            Map.entry("png", "image/png"),
            Map.entry("jpg", "image/jpeg"),
            Map.entry("jpeg", "image/jpeg"),
            Map.entry("webp", "image/webp"),
            Map.entry("zip", "application/zip"));

    private FilePolicy() {
    }

    public static String sanitizeFilename(String rawFilename) {
        if (rawFilename == null || rawFilename.isBlank()) {
            throw new InvalidParameterException("文件名不能为空");
        }
        String normalized = rawFilename.replace('\\', '/');
        int lastSlash = normalized.lastIndexOf('/');
        String base = lastSlash >= 0 ? normalized.substring(lastSlash + 1) : normalized;
        var sb = new StringBuilder(base.length());
        for (int i = 0; i < base.length(); i++) {
            char c = base.charAt(i);
            if (c < 0x20 || c == 0x7F || c == '"' || c == ';') {
                continue;
            }
            sb.append(c);
        }
        String sanitized = sb.toString().trim();
        if (sanitized.isEmpty() || ".".equals(sanitized) || "..".equals(sanitized)) {
            throw new InvalidParameterException("文件名不合法");
        }
        if (sanitized.length() <= MAX_ORIGINAL_NAME_LEN) {
            return sanitized;
        }
        int dot = sanitized.lastIndexOf('.');
        if (dot > 0 && sanitized.length() - dot <= 16) {
            String suffix = sanitized.substring(dot);
            return sanitized.substring(0, MAX_ORIGINAL_NAME_LEN - suffix.length()) + suffix;
        }
        return sanitized.substring(0, MAX_ORIGINAL_NAME_LEN);
    }

    public static String extractAndValidateExtension(String sanitizedFilename, boolean imageOnly) {
        int dot = sanitizedFilename.lastIndexOf('.');
        if (dot <= 0 || dot >= sanitizedFilename.length() - 1) {
            throw new BusinessException(InfraErrorCodes.FILE_TYPE_NOT_ALLOWED);
        }
        String ext = sanitizedFilename.substring(dot + 1).toLowerCase(Locale.ROOT);
        if (!SAFE_CONTENT_TYPES.containsKey(ext)) {
            throw new BusinessException(InfraErrorCodes.FILE_TYPE_NOT_ALLOWED);
        }
        if (imageOnly && !IMAGE_EXTENSIONS.contains(ext)) {
            throw new BusinessException(InfraErrorCodes.FILE_TYPE_NOT_ALLOWED);
        }
        return ext;
    }

    public static void validateMagicBytes(String extension, byte[] bytes) {
        if (bytes == null || bytes.length == 0) {
            throw new BusinessException(InfraErrorCodes.FILE_EMPTY);
        }
        boolean matched = switch (extension) {
            case "pdf" -> matchesPrefix(bytes, 0x25, 0x50, 0x44, 0x46, 0x2D); // %PDF-
            case "png" -> matchesPrefix(bytes, 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A);
            case "jpg", "jpeg" -> matchesPrefix(bytes, 0xFF, 0xD8, 0xFF);
            case "webp" -> bytes.length >= 12
                    && matchesPrefix(bytes, 0x52, 0x49, 0x46, 0x46) // RIFF
                    && matchesAt(bytes, 8, 0x57, 0x45, 0x42, 0x50); // WEBP
            case "zip", "docx", "xlsx", "pptx" ->
                    matchesPrefix(bytes, 0x50, 0x4B, 0x03, 0x04)
                            || matchesPrefix(bytes, 0x50, 0x4B, 0x05, 0x06)
                            || matchesPrefix(bytes, 0x50, 0x4B, 0x07, 0x08);
            case "doc", "xls", "ppt" ->
                    matchesPrefix(bytes, 0xD0, 0xCF, 0x11, 0xE0, 0xA1, 0xB1, 0x1A, 0xE1);
            case "txt", "csv" -> containsNoNullByte(bytes);
            default -> false;
        };
        if (!matched) {
            throw new BusinessException(InfraErrorCodes.FILE_TYPE_NOT_ALLOWED);
        }
    }

    public static String safeContentType(String extension) {
        return SAFE_CONTENT_TYPES.getOrDefault(extension, "application/octet-stream");
    }

    public static boolean isInlineSafe(String extension) {
        return extension != null && IMAGE_EXTENSIONS.contains(extension.toLowerCase(Locale.ROOT));
    }

    public static String normalizeOptionalBizType(String bizType) {
        if (bizType == null || bizType.isBlank()) {
            return null;
        }
        return normalizeBizType(bizType);
    }

    public static String normalizeBizType(String bizType) {
        if (bizType == null || bizType.isBlank()) {
            throw new InvalidParameterException("bizType 不能为空");
        }
        String trimmed = bizType.trim().toLowerCase(Locale.ROOT);
        if (trimmed.length() > 32) {
            throw new InvalidParameterException("bizType 长度不能超过 32 个字符");
        }
        return trimmed;
    }

    private static boolean matchesPrefix(byte[] bytes, int... expected) {
        return matchesAt(bytes, 0, expected);
    }

    private static boolean matchesAt(byte[] bytes, int offset, int... expected) {
        if (bytes.length < offset + expected.length) {
            return false;
        }
        for (int i = 0; i < expected.length; i++) {
            if ((bytes[offset + i] & 0xFF) != expected[i]) {
                return false;
            }
        }
        return true;
    }

    private static boolean containsNoNullByte(byte[] bytes) {
        int scanLimit = Math.min(bytes.length, 4096);
        for (int i = 0; i < scanLimit; i++) {
            if (bytes[i] == 0x00) {
                return false;
            }
        }
        return true;
    }
}

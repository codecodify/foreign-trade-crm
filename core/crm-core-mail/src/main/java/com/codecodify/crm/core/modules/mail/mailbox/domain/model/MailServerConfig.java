package com.codecodify.crm.core.modules.mail.mailbox.domain.model;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.net.InetAddress;
import java.util.Locale;

/**
 * 邮箱服务器连接参数值对象，包含 SMTP 与 IMAP 主机、端口、SSL 开关及防 SSRF 校验规则。
 */
public record MailServerConfig(
        String smtpHost,
        int smtpPort,
        boolean smtpSsl,
        String imapHost,
        int imapPort,
        boolean imapSsl) {

    private static final int MAX_HOST_LENGTH = 255;

    public MailServerConfig {
        smtpHost = normalizeHost(smtpHost, "smtpHost");
        imapHost = normalizeHost(imapHost, "imapHost");
        validatePort(smtpPort, "smtpPort");
        validatePort(imapPort, "imapPort");
    }

    /**
     * 校验主机名合法性并阻断内网及云元数据保留地址；默认环境下同时拒绝本机回环地址。
     */
    public void validateHosts(boolean allowLoopback) {
        validateSingleHost(smtpHost, "smtpHost", allowLoopback);
        validateSingleHost(imapHost, "imapHost", allowLoopback);
    }

    private static String normalizeHost(String rawHost, String field) {
        if (rawHost == null || rawHost.isBlank()) {
            throw new InvalidParameterException(field + " 不能为空");
        }
        String trimmed = rawHost.trim().toLowerCase(Locale.ROOT);
        if (trimmed.length() > MAX_HOST_LENGTH) {
            throw new InvalidParameterException(field + " 长度不能超过 " + MAX_HOST_LENGTH + " 个字符");
        }
        if (trimmed.contains("://") || trimmed.indexOf('/') >= 0 || trimmed.indexOf('\\') >= 0) {
            throw new InvalidParameterException(field + " 请填写纯主机域名或 IP，不要包含协议或路径");
        }
        for (int i = 0; i < trimmed.length(); i++) {
            char ch = trimmed.charAt(i);
            if (Character.isWhitespace(ch) || Character.isISOControl(ch)) {
                throw new InvalidParameterException(field + " 不能包含空白或控制字符");
            }
        }
        return trimmed;
    }

    private static void validatePort(int port, String field) {
        if (port < 1 || port > 65_535) {
            throw new InvalidParameterException(field + " 必须在 1 到 65535 之间");
        }
    }

    private static void validateSingleHost(String host, String field, boolean allowLoopback) {
        String unwrapped = stripIpv6Brackets(host);
        if (unwrapped.startsWith("169.254.") || unwrapped.startsWith("fe80:")
                || "metadata.google.internal".equals(unwrapped)) {
            throw new InvalidParameterException(field + " 禁止使用链路本地或云元数据地址");
        }
        boolean isLoopbackLiteral = "localhost".equals(unwrapped)
                || unwrapped.endsWith(".localhost")
                || unwrapped.startsWith("127.")
                || "::1".equals(unwrapped)
                || "0:0:0:0:0:0:0:1".equals(unwrapped)
                || "0.0.0.0".equals(unwrapped);

        InetAddress literal = parseIpLiteral(unwrapped);
        if (literal != null) {
            if (literal.isLinkLocalAddress() || literal.isMulticastAddress()) {
                throw new InvalidParameterException(field + " 禁止使用链路本地或组播 IP 地址");
            }
            if (!allowLoopback && (literal.isLoopbackAddress() || literal.isAnyLocalAddress())) {
                throw new InvalidParameterException(field + " 不允许填写本机回环或通配地址");
            }
            return;
        }
        if (!allowLoopback && isLoopbackLiteral) {
            throw new InvalidParameterException(field + " 不允许填写本机回环或 localhost 地址");
        }
    }

    private static String stripIpv6Brackets(String host) {
        if (host.startsWith("[") && host.endsWith("]") && host.length() > 2) {
            return host.substring(1, host.length() - 1);
        }
        return host;
    }

    private static InetAddress parseIpLiteral(String candidate) {
        try {
            return InetAddress.ofLiteral(candidate);
        } catch (IllegalArgumentException _) {
            return null;
        }
    }
}

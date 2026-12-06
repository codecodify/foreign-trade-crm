package com.codecodify.crm.core.modules.mail.mailbox.application.port;

/**
 * 邮件 HTML 正文安全净化与纯文本提取端口。
 */
public interface MailHtmlSanitizerPort {

    /** 按严格白名单过滤危险标签、脚本、外链追踪图片与内联事件。 */
    String sanitizeHtml(String rawHtml);

    /** 从原始 HTML 提取可读纯文本摘要。 */
    String extractPlainText(String rawHtml);
}

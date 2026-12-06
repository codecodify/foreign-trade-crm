package com.codecodify.crm.core.modules.mail.mailbox.infrastructure.sanitizer;

import com.codecodify.crm.core.modules.mail.mailbox.application.port.MailHtmlSanitizerPort;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.safety.Safelist;
import org.springframework.stereotype.Component;

/**
 * 基于 Jsoup 的邮件 HTML 安全净化器：
 * 剔除脚本、内嵌框架、表单、内联事件与外链图片（阻断 XSS 与邮件打开追踪像素），仅保留安全排版标签与链接。
 */
@Component
public class JsoupMailHtmlSanitizer implements MailHtmlSanitizerPort {

    private static final Safelist MAIL_SAFELIST = new Safelist()
            .addTags(
                    "a", "b", "blockquote", "br", "caption", "code", "col", "colgroup",
                    "dd", "div", "dl", "dt", "em", "h1", "h2", "h3", "h4", "h5", "h6",
                    "hr", "i", "li", "ol", "p", "pre", "q", "s", "small", "span",
                    "strong", "sub", "sup", "table", "tbody", "td", "tfoot", "th",
                    "thead", "tr", "u", "ul")
            .addAttributes("a", "href", "title")
            .addAttributes("blockquote", "cite")
            .addAttributes("col", "span")
            .addAttributes("colgroup", "span")
            .addAttributes("td", "colspan", "rowspan")
            .addAttributes("th", "colspan", "rowspan")
            .addProtocols("a", "href", "http", "https", "mailto")
            .addProtocols("blockquote", "cite", "http", "https")
            .addEnforcedAttribute("a", "rel", "noopener noreferrer")
            .addEnforcedAttribute("a", "target", "_blank");

    @Override
    public String sanitizeHtml(String rawHtml) {
        if (rawHtml == null || rawHtml.isBlank()) {
            return null;
        }
        String cleaned = Jsoup.clean(rawHtml, "", MAIL_SAFELIST,
                new Document.OutputSettings().prettyPrint(false));
        String trimmed = cleaned.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    @Override
    public String extractPlainText(String rawHtml) {
        if (rawHtml == null || rawHtml.isBlank()) {
            return null;
        }
        Document doc = Jsoup.parse(rawHtml);
        for (Element br : doc.select("br")) {
            br.after("\n");
        }
        for (Element block : doc.select("p,div,li,tr,h1,h2,h3,h4,h5,h6")) {
            block.after("\n");
        }
        String text = doc.text().trim();
        return text.isEmpty() ? null : text;
    }
}

package com.codecodify.crm.core.modules.customer.profile.domain.model;

import java.util.Locale;
import java.util.Set;

/**
 * 常见公共邮箱域名清单。
 * 属于公共邮箱的联系人仅按完整邮箱地址查重，不提取域名写入 email_domain 参与企业域名判重。
 */
public final class PublicEmailDomains {

    private static final Set<String> PUBLIC_DOMAINS = Set.of(
            "gmail.com",
            "googlemail.com",
            "outlook.com",
            "hotmail.com",
            "live.com",
            "msn.com",
            "yahoo.com",
            "yahoo.co.uk",
            "yahoo.co.jp",
            "icloud.com",
            "me.com",
            "mac.com",
            "aol.com",
            "mail.ru",
            "yandex.com",
            "yandex.ru",
            "proton.me",
            "protonmail.com",
            "gmx.com",
            "gmx.de",
            "web.de",
            "zoho.com",
            "qq.com",
            "vip.qq.com",
            "foxmail.com",
            "163.com",
            "126.com",
            "yeah.net",
            "sina.com",
            "sohu.com",
            "aliyun.com",
            "139.com",
            "189.cn"
    );

    private PublicEmailDomains() {
    }

    /** 判断给定域名是否属于公共邮箱服务商。 */
    public static boolean isPublic(String domain) {
        if (domain == null || domain.isBlank()) {
            return false;
        }
        return PUBLIC_DOMAINS.contains(domain.trim().toLowerCase(Locale.ROOT));
    }
}

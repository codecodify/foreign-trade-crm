package com.codecodify.crm.core.modules.inquiry.inbox.application;

import com.codecodify.crm.core.modules.inquiry.api.InquiryClassifier;
import com.codecodify.crm.core.modules.inquiry.api.dto.InquiryClassificationResult;
import com.codecodify.crm.core.modules.inquiry.api.dto.InquiryClassifyContext;
import com.codecodify.crm.core.modules.inquiry.api.dto.InquiryGrade;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;

/**
 * Core 默认的基于业务规则的外贸询盘分级器实现（Pro 版可通过 {@code @Primary} AI 分级器覆盖）。
 */
@Component
class DefaultRuleInquiryClassifier implements InquiryClassifier {

    private static final List<String> SPAM_KEYWORDS = List.of(
            "seo service", "backlink", "casino", "viagra", "crypto giveaway", "web design agency");

    @Override
    public InquiryClassificationResult classify(InquiryClassifyContext context) {
        if (context == null) {
            return new InquiryClassificationResult(InquiryGrade.C, "未提供询盘上下文，默认标记为待核实");
        }
        String combinedText = ((context.subject() == null ? "" : context.subject()) + " "
                + (context.content() == null ? "" : context.content()))
                .toLowerCase(Locale.ROOT);
        for (String keyword : SPAM_KEYWORDS) {
            if (combinedText.contains(keyword)) {
                return new InquiryClassificationResult(
                        InquiryGrade.SPAM,
                        "命中垃圾推销特征关键词：" + keyword);
            }
        }

        boolean hasCompanyOrWebsite = notBlank(context.companyName()) || notBlank(context.website());
        boolean hasProductOrQty = context.productId() != null
                || context.productCategoryId() != null
                || (context.expectedQuantity() != null && context.expectedQuantity() > 0);
        boolean hasContactChannel = notBlank(context.email())
                || notBlank(context.mobile())
                || notBlank(context.whatsapp());

        if (hasCompanyOrWebsite && hasProductOrQty && hasContactChannel) {
            return new InquiryClassificationResult(
                    InquiryGrade.A,
                    "高意向询盘：包含明确买家公司/网址、具体意向产品或数量及有效联系方式");
        }
        if (hasContactChannel) {
            return new InquiryClassificationResult(
                    InquiryGrade.B,
                    "普通有效询盘：包含明确联系方式");
        }
        return new InquiryClassificationResult(
                InquiryGrade.C,
                "待核实询盘：缺少买家有效联系方式");
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }
}

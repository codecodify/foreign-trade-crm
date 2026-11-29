package com.codecodify.crm.core.modules.inquiry.api;

import com.codecodify.crm.core.modules.inquiry.api.dto.InquiryClassificationResult;
import com.codecodify.crm.core.modules.inquiry.api.dto.InquiryClassifyContext;

/**
 * 外贸询盘分级与垃圾过滤扩展接口（对齐 Core项目目录结构 §4.2）：
 * Core 模块内置基于规则的默认实现，Pro 模块可提供基于 AI 的 {@code @Primary} 实现覆盖。
 */
public interface InquiryClassifier {

    /**
     * 对新接收的询盘执行意向分级与垃圾识别。
     *
     * @param context 询盘分级上下文
     * @return 分级建议与分级理由
     */
    InquiryClassificationResult classify(InquiryClassifyContext context);
}

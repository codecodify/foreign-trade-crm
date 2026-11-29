package com.codecodify.crm.core.modules.inquiry.api;

import com.codecodify.crm.core.modules.inquiry.api.dto.InquiryDto;

import java.util.Optional;

/**
 * 外贸询盘跨模块只读查询接口（供下游数据看板 statistics 等模块调用）。
 */
public interface InquiryApi {

    /** 按主键查询未删除的外贸询盘；不存在或已删除时返回 {@link Optional#empty()}。 */
    Optional<InquiryDto> getInquiry(long id);
}

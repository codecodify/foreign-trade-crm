package com.codecodify.crm.core.modules.inquiry.inbox.adapter.api;

import com.codecodify.crm.core.modules.inquiry.api.InquiryApi;
import com.codecodify.crm.core.modules.inquiry.api.dto.InquiryDto;
import com.codecodify.crm.core.modules.inquiry.inbox.application.InquiryApplicationService;
import com.codecodify.crm.core.modules.inquiry.inbox.application.dto.InquiryView;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * Inquiry 对外公开 Java 接口实现，仅调用本模块应用服务与 DTO。
 */
@Service
@RequiredArgsConstructor
public class InquiryApiImpl implements InquiryApi {

    private final InquiryApplicationService inquiryService;

    @Override
    public Optional<InquiryDto> getInquiry(long id) {
        return inquiryService.getInquiryRaw(id).map(InquiryApiImpl::toDto);
    }

    private static InquiryDto toDto(InquiryView view) {
        return new InquiryDto(
                view.id(),
                view.source(),
                view.subject(),
                view.content(),
                view.companyName(),
                view.contactName(),
                view.email(),
                view.mobile(),
                view.whatsapp(),
                view.website(),
                view.countryCode(),
                view.productId(),
                view.productCategoryId(),
                view.expectedQuantity(),
                view.grade(),
                view.gradeReason(),
                view.status(),
                view.ownerUserId(),
                view.deptId(),
                view.assignRule(),
                view.assignTime(),
                view.slaDeadlineTime(),
                view.firstReplyAt(),
                view.leadId(),
                view.customerId(),
                view.convertTime(),
                view.ignoreReason(),
                view.createTime());
    }
}

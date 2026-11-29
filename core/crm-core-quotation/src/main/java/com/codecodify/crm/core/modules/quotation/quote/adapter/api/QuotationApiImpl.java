package com.codecodify.crm.core.modules.quotation.quote.adapter.api;

import com.codecodify.crm.core.modules.quotation.api.QuotationApi;
import com.codecodify.crm.core.modules.quotation.api.dto.QuotationDto;
import com.codecodify.crm.core.modules.quotation.api.dto.QuotationItemDto;
import com.codecodify.crm.core.modules.quotation.quote.application.QuotationApplicationService;
import com.codecodify.crm.core.modules.quotation.quote.application.dto.QuotationItemView;
import com.codecodify.crm.core.modules.quotation.quote.application.dto.QuotationView;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

/**
 * Quotation 对外公开 Java 接口实现，仅调用本模块应用服务与 DTO。
 */
@Service
@RequiredArgsConstructor
public class QuotationApiImpl implements QuotationApi {

    private final QuotationApplicationService quotationService;

    @Override
    public Optional<QuotationDto> getQuotation(long id) {
        return quotationService.getQuotationRaw(id).map(QuotationApiImpl::toDto);
    }

    @Override
    public Optional<QuotationDto> lockQuotation(long id) {
        return quotationService.lockQuotationRaw(id).map(QuotationApiImpl::toDto);
    }

    private static QuotationDto toDto(QuotationView view) {
        List<QuotationItemDto> items = view.items().stream()
                .map(QuotationApiImpl::toItemDto)
                .toList();
        return new QuotationDto(
                view.id(),
                view.quoteNo(),
                view.customerId(),
                view.opportunityId(),
                view.contactId(),
                view.currency(),
                view.exchangeRate(),
                view.incoterm(),
                view.validUntil(),
                view.discountPercent(),
                view.freightAmount(),
                view.insuranceAmount(),
                view.itemsTotalAmount(),
                view.totalAmount(),
                view.approvalRequired(),
                view.status(),
                view.rejectReason(),
                view.piNo(),
                view.piTime(),
                view.ownerUserId(),
                view.deptId(),
                view.remark(),
                items,
                view.createTime());
    }

    private static QuotationItemDto toItemDto(QuotationItemView item) {
        return new QuotationItemDto(
                item.id(),
                item.quotationId(),
                item.productId(),
                item.sku(),
                item.productName(),
                item.unit(),
                item.quantity(),
                item.recommendedUnitPrice(),
                item.unitPrice(),
                item.totalPrice(),
                item.belowMoq(),
                item.belowFloorPrice(),
                item.remark());
    }
}

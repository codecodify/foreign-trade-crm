package com.codecodify.crm.core.modules.receipt.payment.adapter.api;

import com.codecodify.crm.core.modules.receipt.api.ReceiptApi;
import com.codecodify.crm.core.modules.receipt.api.dto.ReceiptDto;
import com.codecodify.crm.core.modules.receipt.api.dto.ReceiptPlanDto;
import com.codecodify.crm.core.modules.receipt.api.dto.ReceiptStatisticsDto;
import com.codecodify.crm.core.modules.receipt.payment.application.ReceiptApplicationService;
import com.codecodify.crm.core.modules.receipt.payment.application.dto.ReceiptPlanView;
import com.codecodify.crm.core.modules.receipt.payment.application.dto.ReceiptStatisticsView;
import com.codecodify.crm.core.modules.receipt.payment.application.dto.ReceiptView;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Receipt 对外公开 Java 接口实现，仅调用本模块应用服务与 DTO。
 */
@Service
@RequiredArgsConstructor
public class ReceiptApiImpl implements ReceiptApi {

    private final ReceiptApplicationService receiptService;

    @Override
    public Optional<ReceiptDto> getReceipt(long id) {
        return receiptService.getReceiptRaw(id).map(ReceiptApiImpl::toReceiptDto);
    }

    @Override
    public Optional<ReceiptPlanDto> getReceiptPlan(long id) {
        return receiptService.getReceiptPlanRaw(id).map(ReceiptApiImpl::toPlanDto);
    }

    @Override
    public List<ReceiptDto> listReceiptsByOrderId(long orderId) {
        return List.copyOf(receiptService.listReceiptsByOrderIdRaw(orderId).stream()
                .map(ReceiptApiImpl::toReceiptDto)
                .toList());
    }

    @Override
    public List<ReceiptPlanDto> listPlansByOrderId(long orderId) {
        return List.copyOf(receiptService.listPlansByOrderIdRaw(orderId).stream()
                .map(ReceiptApiImpl::toPlanDto)
                .toList());
    }

    @Override
    public BigDecimal sumApprovedReceiptAmountByOrderId(long orderId) {
        return receiptService.sumApprovedReceiptAmountByOrderIdRaw(orderId);
    }

    @Override
    public ReceiptStatisticsDto getStatistics(Instant startTime, Instant endTime, int rankingLimit) {
        ReceiptStatisticsView view = receiptService.getStatisticsRaw(startTime, endTime, rankingLimit);
        return new ReceiptStatisticsDto(
                view.periodApprovedReceipts().stream()
                        .map(item -> new ReceiptStatisticsDto.CurrencyAmount(
                                item.currency(), item.count(), item.amount(), item.mainCurrencyAmount()))
                        .toList(),
                view.totalReceived().stream()
                        .map(item -> new ReceiptStatisticsDto.CurrencyAmount(
                                item.currency(), item.count(), item.amount(), item.mainCurrencyAmount()))
                        .toList(),
                view.receiptAmountRanking().stream()
                        .map(item -> new ReceiptStatisticsDto.OwnerAmount(
                                item.ownerUserId(), item.count(), item.mainCurrencyAmount()))
                        .toList());
    }

    private static ReceiptDto toReceiptDto(ReceiptView view) {
        return new ReceiptDto(
                view.id(),
                view.receiptNo(),
                view.customerId(),
                view.orderId(),
                view.planId(),
                view.paymentType(),
                view.paymentMethod(),
                view.currency(),
                view.exchangeRate(),
                view.amount(),
                view.bankFeeAmount(),
                view.netReceivedAmount(),
                view.receiptDate(),
                view.bankReference(),
                view.status(),
                view.rejectReason(),
                view.approverUserId(),
                view.approveTime(),
                view.ownerUserId(),
                view.deptId(),
                view.remark(),
                view.createTime());
    }

    private static ReceiptPlanDto toPlanDto(ReceiptPlanView view) {
        return new ReceiptPlanDto(
                view.id(),
                view.customerId(),
                view.orderId(),
                view.periodNo(),
                view.paymentType(),
                view.currency(),
                view.plannedAmount(),
                view.plannedDate(),
                view.remindDays(),
                view.receiptId(),
                view.status(),
                view.ownerUserId(),
                view.deptId(),
                view.remark(),
                view.createTime());
    }
}

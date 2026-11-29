package com.codecodify.crm.core.modules.opportunity.pipeline.adapter.web.request;

import com.codecodify.crm.core.modules.opportunity.pipeline.application.dto.OpportunityCreateCommand;
import com.codecodify.crm.core.modules.opportunity.pipeline.application.dto.OpportunityItemCommand;
import com.codecodify.crm.core.modules.opportunity.support.web.binding.StrictOpportunityIdDeserializer;
import com.codecodify.crm.core.modules.opportunity.support.web.binding.StrictOpportunityIntegerDeserializer;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 新建外贸商机 HTTP 请求体。
 */
public record OpportunityCreateRequest(
        @NotBlank(message = "商机名称不能为空")
        @Size(max = 255, message = "商机名称长度不能超过 255 个字符")
        String name,

        @NotNull(message = "关联客户 ID 不能为空")
        @JsonDeserialize(using = StrictOpportunityIdDeserializer.class)
        Long customerId,

        @JsonDeserialize(using = StrictOpportunityIdDeserializer.class)
        Long contactId,

        @Size(max = 32, message = "商机阶段长度不能超过 32 个字符")
        String stage,

        @JsonDeserialize(using = StrictOpportunityIntegerDeserializer.class)
        Integer winRate,

        @Size(max = 8, message = "报价币种长度不能超过 8 个字符")
        String currency,

        BigDecimal expectedAmount,

        LocalDate expectedCloseDate,

        @JsonDeserialize(using = StrictOpportunityIdDeserializer.class)
        Long ownerUserId,

        @Size(max = 1_000, message = "备注长度不能超过 1000 个字符")
        String remark,

        List<@Valid ItemEntry> items) {

    public OpportunityCreateCommand toCommand() {
        List<OpportunityItemCommand> itemCommands = items == null
                ? List.of()
                : items.stream()
                .map(i -> new OpportunityItemCommand(i.productId(), i.quantity(), i.unitPrice(), i.remark()))
                .toList();
        return new OpportunityCreateCommand(
                name,
                customerId,
                contactId,
                stage,
                winRate,
                currency,
                expectedAmount,
                expectedCloseDate,
                ownerUserId,
                remark,
                itemCommands);
    }

    public record ItemEntry(
            @NotNull(message = "产品 ID 不能为空")
            @JsonDeserialize(using = StrictOpportunityIdDeserializer.class)
            Long productId,

            @NotNull(message = "意向采购数量不能为空")
            @JsonDeserialize(using = StrictOpportunityIntegerDeserializer.class)
            Integer quantity,

            BigDecimal unitPrice,

            @Size(max = 500, message = "行备注长度不能超过 500 个字符")
            String remark) {
    }
}

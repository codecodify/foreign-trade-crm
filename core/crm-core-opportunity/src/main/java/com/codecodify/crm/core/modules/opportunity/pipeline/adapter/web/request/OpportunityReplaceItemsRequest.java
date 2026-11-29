package com.codecodify.crm.core.modules.opportunity.pipeline.adapter.web.request;

import com.codecodify.crm.core.modules.opportunity.pipeline.application.dto.OpportunityItemCommand;
import com.codecodify.crm.core.modules.opportunity.support.web.binding.StrictOpportunityIdDeserializer;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.util.List;

/**
 * 整组替换商机意向产品明细 HTTP 请求体。
 */
public record OpportunityReplaceItemsRequest(
        @NotNull(message = "商机 ID 不能为空")
        @JsonDeserialize(using = StrictOpportunityIdDeserializer.class)
        Long opportunityId,

        List<OpportunityCreateRequest.@Valid ItemEntry> items) {

    public List<OpportunityItemCommand> toItemCommands() {
        if (items == null || items.isEmpty()) {
            return List.of();
        }
        return items.stream()
                .map(i -> new OpportunityItemCommand(i.productId(), i.quantity(), i.unitPrice(), i.remark()))
                .toList();
    }
}

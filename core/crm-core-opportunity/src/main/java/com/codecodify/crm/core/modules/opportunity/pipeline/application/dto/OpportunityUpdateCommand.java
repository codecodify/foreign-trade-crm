package com.codecodify.crm.core.modules.opportunity.pipeline.application.dto;

import com.codecodify.crm.core.common.change.FieldChange;
import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 局部更新外贸商机基础资料与预测金额命令。
 */
public record OpportunityUpdateCommand(
        long id,
        FieldChange<String> name,
        FieldChange<Long> contactId,
        FieldChange<String> currency,
        FieldChange<BigDecimal> expectedAmount,
        FieldChange<Integer> winRate,
        FieldChange<LocalDate> expectedCloseDate,
        FieldChange<String> remark) {

    public OpportunityUpdateCommand {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        FieldChange.requireNonNull("name", name);
        FieldChange.requireNullable("contactId", contactId);
        FieldChange.requireNonNull("currency", currency);
        FieldChange.requireNonNull("expectedAmount", expectedAmount);
        FieldChange.requireNonNull("winRate", winRate);
        FieldChange.requireNullable("expectedCloseDate", expectedCloseDate);
        FieldChange.requireNullable("remark", remark);
    }
}

package com.codecodify.crm.core.modules.opportunity.pipeline.adapter.web.binding;

import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.opportunity.pipeline.application.dto.OpportunityUpdateCommand;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

import static com.codecodify.crm.core.modules.opportunity.support.web.binding.OpportunityJsonObjectPatchReader.decimalChange;
import static com.codecodify.crm.core.modules.opportunity.support.web.binding.OpportunityJsonObjectPatchReader.integerChange;
import static com.codecodify.crm.core.modules.opportunity.support.web.binding.OpportunityJsonObjectPatchReader.localDateChange;
import static com.codecodify.crm.core.modules.opportunity.support.web.binding.OpportunityJsonObjectPatchReader.longChange;
import static com.codecodify.crm.core.modules.opportunity.support.web.binding.OpportunityJsonObjectPatchReader.requireLong;
import static com.codecodify.crm.core.modules.opportunity.support.web.binding.OpportunityJsonObjectPatchReader.requireObjectBody;
import static com.codecodify.crm.core.modules.opportunity.support.web.binding.OpportunityJsonObjectPatchReader.stringChange;

/**
 * 外贸商机局部更新请求绑定器。
 */
@Component
public class OpportunityUpdateBinder {

    public OpportunityUpdateCommand bind(JsonNode request) {
        ObjectNode body = requireObjectBody(request);
        long id = requireLong(body, "id");
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        return new OpportunityUpdateCommand(
                id,
                stringChange(body, "name"),
                longChange(body, "contactId"),
                stringChange(body, "currency"),
                decimalChange(body, "expectedAmount"),
                integerChange(body, "winRate"),
                localDateChange(body, "expectedCloseDate"),
                stringChange(body, "remark"));
    }
}

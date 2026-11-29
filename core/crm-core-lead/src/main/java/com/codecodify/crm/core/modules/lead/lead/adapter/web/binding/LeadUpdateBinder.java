package com.codecodify.crm.core.modules.lead.lead.adapter.web.binding;

import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.lead.lead.application.dto.LeadUpdateCommand;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

import static com.codecodify.crm.core.modules.lead.support.web.binding.LeadJsonObjectPatchReader.instantChange;
import static com.codecodify.crm.core.modules.lead.support.web.binding.LeadJsonObjectPatchReader.requireLong;
import static com.codecodify.crm.core.modules.lead.support.web.binding.LeadJsonObjectPatchReader.requireObjectBody;
import static com.codecodify.crm.core.modules.lead.support.web.binding.LeadJsonObjectPatchReader.stringChange;

/**
 * 外贸线索局部更新请求绑定器。
 */
@Component
public class LeadUpdateBinder {

    public LeadUpdateCommand bind(JsonNode request) {
        ObjectNode body = requireObjectBody(request);
        long id = requireLong(body, "id");
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        return new LeadUpdateCommand(
                id,
                stringChange(body, "name"),
                stringChange(body, "contactName"),
                stringChange(body, "contactTitle"),
                stringChange(body, "email"),
                stringChange(body, "mobile"),
                stringChange(body, "whatsapp"),
                stringChange(body, "website"),
                stringChange(body, "countryCode"),
                stringChange(body, "source"),
                stringChange(body, "productIntent"),
                instantChange(body, "contactNextTime"),
                stringChange(body, "remark"));
    }
}

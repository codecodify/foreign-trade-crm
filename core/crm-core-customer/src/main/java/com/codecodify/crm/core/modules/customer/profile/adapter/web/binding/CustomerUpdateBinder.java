package com.codecodify.crm.core.modules.customer.profile.adapter.web.binding;

import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerUpdateCommand;
import com.codecodify.crm.core.modules.customer.support.web.binding.CustomerJsonObjectPatchReader;
import org.springframework.stereotype.Component;
import tools.jackson.databind.node.ObjectNode;

/**
 * 将 PUT /admin-api/customer/update 的原始 JSON 解析为更新命令，区分未传、显式 null 与传入新值。
 */
@Component
public class CustomerUpdateBinder {

    public CustomerUpdateCommand bind(ObjectNode body) {
        return new CustomerUpdateCommand(
                CustomerJsonObjectPatchReader.requireLong(body, "id"),
                CustomerJsonObjectPatchReader.stringChange(body, "name"),
                CustomerJsonObjectPatchReader.stringChange(body, "website"),
                CustomerJsonObjectPatchReader.stringChange(body, "countryCode"),
                CustomerJsonObjectPatchReader.stringChange(body, "level"),
                CustomerJsonObjectPatchReader.stringChange(body, "stage"),
                CustomerJsonObjectPatchReader.stringChange(body, "source"),
                CustomerJsonObjectPatchReader.stringChange(body, "tags"),
                CustomerJsonObjectPatchReader.instantChange(body, "contactNextTime"),
                CustomerJsonObjectPatchReader.stringChange(body, "remark"));
    }
}

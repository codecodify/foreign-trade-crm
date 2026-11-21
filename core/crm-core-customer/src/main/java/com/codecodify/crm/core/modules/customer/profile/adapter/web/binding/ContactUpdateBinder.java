package com.codecodify.crm.core.modules.customer.profile.adapter.web.binding;

import com.codecodify.crm.core.modules.customer.profile.application.dto.ContactUpdateCommand;
import com.codecodify.crm.core.modules.customer.support.web.binding.CustomerJsonObjectPatchReader;
import org.springframework.stereotype.Component;
import tools.jackson.databind.node.ObjectNode;

/**
 * 将 PUT /admin-api/customer/contact/update 的原始 JSON 解析为更新命令，区分未传、显式 null 与传入新值。
 */
@Component
public class ContactUpdateBinder {

    public ContactUpdateCommand bind(ObjectNode body) {
        return new ContactUpdateCommand(
                CustomerJsonObjectPatchReader.requireLong(body, "id"),
                CustomerJsonObjectPatchReader.stringChange(body, "name"),
                CustomerJsonObjectPatchReader.stringChange(body, "title"),
                CustomerJsonObjectPatchReader.stringChange(body, "email"),
                CustomerJsonObjectPatchReader.stringChange(body, "mobile"),
                CustomerJsonObjectPatchReader.stringChange(body, "whatsapp"),
                CustomerJsonObjectPatchReader.stringChange(body, "remark"));
    }
}

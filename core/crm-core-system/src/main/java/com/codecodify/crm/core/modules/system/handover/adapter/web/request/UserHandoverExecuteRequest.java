package com.codecodify.crm.core.modules.system.handover.adapter.web.request;

import com.codecodify.crm.core.modules.system.handover.application.dto.UserHandoverExecuteCommand;
import com.codecodify.crm.core.modules.system.support.web.binding.StrictIdDeserializer;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * 执行员工离职一键交接请求体。
 */
public record UserHandoverExecuteRequest(
        @NotNull @JsonDeserialize(using = StrictIdDeserializer.class) Long fromUserId,
        @NotNull @JsonDeserialize(using = StrictIdDeserializer.class) Long targetUserId,
        String customerStrategy,
        Boolean disableSourceUser,
        @Size(max = 255, message = "交接原因长度不能超过 255 个字符") String reason) {

    public UserHandoverExecuteCommand toCommand() {
        return new UserHandoverExecuteCommand(
                fromUserId,
                targetUserId,
                customerStrategy,
                disableSourceUser == null || disableSourceUser,
                reason);
    }
}

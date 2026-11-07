package com.codecodify.crm.core.modules.system.user.adapter.web.request;

import com.codecodify.crm.core.modules.system.user.adapter.web.binding.UserIdDeserializer;
import com.codecodify.crm.core.modules.system.user.adapter.web.binding.UserIntegerDeserializer;
import com.codecodify.crm.core.modules.system.user.adapter.web.binding.UserHttpTimes;
import com.codecodify.crm.core.modules.system.user.application.dto.UserCreateCommand;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

/** 创建用户请求；password 省略时由服务端安全随机生成并只返回一次。 */
public record UserCreateRequest(
        @NotBlank @Size(max = 64) String username,
        @Size(min = 6, max = 72) String password,
        @NotBlank @Size(max = 64) String nickname,
        @JsonDeserialize(using = UserIdDeserializer.class) Long deptId,
        @Email @Size(max = 128) String email,
        @Size(max = 32) String mobile,
        String workStartTime,
        String workEndTime,
        @JsonDeserialize(using = UserIntegerDeserializer.class) Integer status,
        @Size(max = 500) String remark) {

    /** 转换为应用命令；工作时间按 HH:mm[:ss] 解析，成对规则由领域值对象校验。 */
    public UserCreateCommand toCommand() {
        return new UserCreateCommand(username, password, nickname, deptId, email, mobile,
                workStartTime == null ? null : UserHttpTimes.parseText(workStartTime, "workStartTime"),
                workEndTime == null ? null : UserHttpTimes.parseText(workEndTime, "workEndTime"),
                null, status, remark);
    }
}

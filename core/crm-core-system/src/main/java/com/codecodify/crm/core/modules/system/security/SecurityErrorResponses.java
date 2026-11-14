package com.codecodify.crm.core.modules.system.security;

import com.codecodify.crm.core.common.error.ErrorBody;
import jakarta.servlet.http.HttpServletResponse;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;

/** 安全链统一的 JSON 错误输出；仅安全适配内部使用，保持与统一错误映射相同的 {code, message} 结构。 */
final class SecurityErrorResponses {

    private SecurityErrorResponses() {
    }

    static void write(HttpServletResponse response, int status, String message, ObjectMapper mapper)
            throws IOException {
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        mapper.writeValue(response.getWriter(), new ErrorBody(status, message));
    }
}

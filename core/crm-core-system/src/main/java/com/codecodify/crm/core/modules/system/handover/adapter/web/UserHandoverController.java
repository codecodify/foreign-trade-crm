package com.codecodify.crm.core.modules.system.handover.adapter.web;

import com.codecodify.crm.core.common.annotation.OperateLog;
import com.codecodify.crm.core.modules.system.handover.adapter.web.request.UserHandoverExecuteRequest;
import com.codecodify.crm.core.modules.system.handover.adapter.web.response.UserHandoverPreviewResponse;
import com.codecodify.crm.core.modules.system.handover.adapter.web.response.UserHandoverResultResponse;
import com.codecodify.crm.core.modules.system.handover.application.UserHandoverService;
import com.codecodify.crm.core.modules.system.support.web.binding.HttpIds;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 员工离职工作一键交接 HTTP 接口：仅限持有 {@code system:user:handover} 权限的管理员操作。
 */
@RestController
@RequestMapping("/admin-api/system/user/handover")
@RequiredArgsConstructor
public class UserHandoverController {

    private final UserHandoverService userHandoverService;

    /** 统计指定员工当前名下的活跃业务记录数量。 */
    @GetMapping("/preview")
    @PreAuthorize("@permission.hasPermission('system:user:handover')")
    public UserHandoverPreviewResponse preview(@RequestParam("fromUserId") String fromUserId) {
        return UserHandoverPreviewResponse.from(
                userHandoverService.preview(HttpIds.parseText(fromUserId, "fromUserId")));
    }

    /** 执行离职工作一键交接，并按请求决定是否同步禁用离职账号。 */
    @PostMapping("/execute")
    @PreAuthorize("@permission.hasPermission('system:user:handover')")
    @OperateLog(module = "system", type = "handover", action = "execute")
    public UserHandoverResultResponse execute(@Valid @RequestBody UserHandoverExecuteRequest request) {
        return UserHandoverResultResponse.from(userHandoverService.execute(request.toCommand()));
    }
}

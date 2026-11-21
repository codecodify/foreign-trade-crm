package com.codecodify.crm.core.modules.system.user.adapter.web;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;
import com.codecodify.crm.core.modules.system.api.sensitive.Masking;
import com.codecodify.crm.core.modules.system.api.sensitive.MaskingMode;
import com.codecodify.crm.core.modules.system.support.web.binding.HttpIds;
import com.codecodify.crm.core.modules.system.support.web.binding.JsonObjectPatchReader;
import com.codecodify.crm.core.modules.system.support.web.response.MutationResponse;
import com.codecodify.crm.core.modules.system.user.adapter.web.binding.UserUpdateBinder;
import com.codecodify.crm.core.modules.system.user.adapter.web.request.UserCreateRequest;
import com.codecodify.crm.core.modules.system.user.adapter.web.request.UserPageRequest;
import com.codecodify.crm.core.modules.system.user.adapter.web.request.UserPasswordRequest;
import com.codecodify.crm.core.modules.system.user.adapter.web.request.UserStatusRequest;
import com.codecodify.crm.core.modules.system.user.adapter.web.response.UserCreateResponse;
import com.codecodify.crm.core.modules.system.user.adapter.web.response.UserPageResponse;
import com.codecodify.crm.core.modules.system.user.adapter.web.response.UserResponse;
import com.codecodify.crm.core.modules.system.user.adapter.web.response.UserSimpleResponse;
import com.codecodify.crm.core.modules.system.user.application.UserApplicationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

import java.util.List;

/**
 * 用户管理 HTTP 接口。未单独标注 @PreAuthorize 的接口仍受全局安全链的登录保护，不得随意添加 @PermitAll。
 */
@RestController
@RequestMapping("/admin-api/system/user")
@RequiredArgsConstructor
public class UserController {

    /** 用户应用服务。 */
    private final UserApplicationService userService;
    /** 更新参数绑定器，用来区分字段“未传”与“显式传 null”。 */
    private final UserUpdateBinder updateBinder;

    /** 创建用户，返回新账号与明文初始密码（只此一次）。 */
    @PostMapping("/create")
    @PreAuthorize("@permission.hasPermission('system:user:create')")
    public UserCreateResponse create(@Valid @RequestBody UserCreateRequest request) {
        return UserCreateResponse.from(userService.createUser(request.toCommand()));
    }

    /** 局部更新基本资料/部门/工作时间；通过原始 JSON 区分“未传字段”与“显式传 null”。 */
    @PutMapping("/update")
    @PreAuthorize("@permission.hasPermission('system:user:update')")
    public MutationResponse update(@RequestBody JsonNode request) {
        var command = updateBinder.bind(JsonObjectPatchReader.requireObjectBody(request));
        return MutationResponse.of(userService.updateUser(command));
    }

    /** 启用/禁用；禁用即触发吊销全部会话。 */
    @PutMapping("/update-status")
    @PreAuthorize("@permission.hasPermission('system:user:update')")
    public MutationResponse updateStatus(@Valid @RequestBody UserStatusRequest request) {
        return MutationResponse.of(userService.updateUserStatus(request.id(), request.status()));
    }

    /** 逻辑删除；命中有效会话或部门负责人引用即拒绝。 */
    @DeleteMapping("/delete")
    @PreAuthorize("@permission.hasPermission('system:user:delete')")
    public MutationResponse delete(@RequestParam("id") String id) {
        userService.deleteUser(HttpIds.parseText(id, "id"));
        return MutationResponse.OK;
    }

    /** 查询用户详情，按明文权限控制 email/mobile 输出。 */
    @GetMapping("/get")
    @PreAuthorize("@permission.hasPermission('system:user:query')")
    @Masking(MaskingMode.BY_PERMISSION)
    public UserResponse get(@RequestParam("id") String id) {
        long targetId = HttpIds.parseText(id, "id");
        var userView = userService.getUser(targetId)
                .orElseThrow(() -> new BusinessException(SystemErrorCodes.USER_NOT_FOUND));
        return UserResponse.from(userView);
    }

    /** 分页查询，列表强制对 email/mobile 打码输出。 */
    @GetMapping("/page")
    @PreAuthorize("@permission.hasPermission('system:user:query')")
    @Masking(MaskingMode.ALWAYS_MASKED)
    public UserPageResponse page(UserPageRequest request) {
        var page = userService.getUserPage(request == null ? null : request.toQuery());
        return new UserPageResponse(page.total(), page.items().stream().map(UserResponse::from).toList());
    }

    /** 下拉框用的启用用户精简列表；登录即可访问。 */
    @GetMapping("/simple-list")
    public List<UserSimpleResponse> simpleList() {
        return userService.getSimpleUsers().stream()
                .map(user -> new UserSimpleResponse(Long.toString(user.id()), user.nickname()))
                .toList();
    }

    /** 修改自己的密码；目标身份取自当前登录上下文，不接受请求指定他人。 */
    @PutMapping("/update-password")
    public MutationResponse updatePassword(@Valid @RequestBody UserPasswordRequest request) {
        userService.updateOwnPassword(request.oldPassword(), request.newPassword());
        return MutationResponse.OK;
    }

    /** 强制下线指定用户，吊销其全部会话。 */
    @DeleteMapping("/delete-token")
    @PreAuthorize("@permission.hasPermission('system:user:delete-token')")
    public MutationResponse deleteToken(@RequestParam("userId") String userId) {
        userService.revokeUserTokens(HttpIds.parseText(userId, "userId"));
        return MutationResponse.OK;
    }
}

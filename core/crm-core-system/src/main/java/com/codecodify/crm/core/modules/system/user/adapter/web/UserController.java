package com.codecodify.crm.core.modules.system.user.adapter.web;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;
import com.codecodify.crm.core.modules.system.user.adapter.web.binding.UserHttpIds;
import com.codecodify.crm.core.modules.system.user.adapter.web.binding.UserUpdateBinder;
import com.codecodify.crm.core.modules.system.user.adapter.web.request.UserCreateRequest;
import com.codecodify.crm.core.modules.system.user.adapter.web.request.UserPageRequest;
import com.codecodify.crm.core.modules.system.user.adapter.web.request.UserPasswordRequest;
import com.codecodify.crm.core.modules.system.user.adapter.web.request.UserStatusRequest;
import com.codecodify.crm.core.modules.system.user.adapter.web.response.UserCreateResponse;
import com.codecodify.crm.core.modules.system.user.adapter.web.response.UserMutationResponse;
import com.codecodify.crm.core.modules.system.user.adapter.web.response.UserPageResponse;
import com.codecodify.crm.core.modules.system.user.adapter.web.response.UserResponse;
import com.codecodify.crm.core.modules.system.user.adapter.web.response.UserSimpleResponse;
import com.codecodify.crm.core.modules.system.user.application.UserApplicationService;
import jakarta.validation.Valid;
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
import tools.jackson.databind.node.ObjectNode;

import java.util.List;

/**
 * 用户管理 HTTP 接口。无权限注解的端点仍受统一请求链的登录保护约束，
 * 不能标记 @PermitAll；方法授权在统一安全链落地后实际生效。
 */
@RestController
@RequestMapping("/admin-api/system/user")
public class UserController {

    /** 用户应用服务。 */
    private final UserApplicationService userService;
    /** 更新请求绑定器，保留字段三态。 */
    private final UserUpdateBinder updateBinder;

    public UserController(UserApplicationService userService, UserUpdateBinder updateBinder) {
        this.userService = userService;
        this.updateBinder = updateBinder;
    }

    /** 创建用户，返回新账号与明文初始密码（只此一次）。 */
    @PostMapping("/create")
    @PreAuthorize("@permission.hasPermission('system:user:create')")
    public UserCreateResponse create(@Valid @RequestBody UserCreateRequest request) {
        return UserCreateResponse.from(userService.createUser(request.toCommand()));
    }

    /** 局部更新基本资料/部门/工作时间，原始 JSON 绑定以区分"未传"与"显式 null"。 */
    @PutMapping("/update")
    @PreAuthorize("@permission.hasPermission('system:user:update')")
    public UserMutationResponse update(@RequestBody JsonNode request) {
        if (!(request instanceof ObjectNode body)) {
            throw new IllegalArgumentException("请求体必须是 JSON 对象");
        }
        return new UserMutationResponse(userService.updateUser(updateBinder.bind(body)));
    }

    /** 启用/禁用；禁用即触发吊销全部会话。 */
    @PutMapping("/update-status")
    @PreAuthorize("@permission.hasPermission('system:user:update')")
    public UserMutationResponse updateStatus(@Valid @RequestBody UserStatusRequest request) {
        return new UserMutationResponse(userService.updateUserStatus(request.id(), request.status()));
    }

    /** 逻辑删除；命中有效会话或部门负责人引用即拒绝。 */
    @DeleteMapping("/delete")
    @PreAuthorize("@permission.hasPermission('system:user:delete')")
    public UserMutationResponse delete(@RequestParam("id") String id) {
        userService.deleteUser(UserHttpIds.parseText(id, "id"));
        return new UserMutationResponse(true);
    }

    /** 查询用户详情，不存在时报错。 */
    @GetMapping("/get")
    @PreAuthorize("@permission.hasPermission('system:user:query')")
    public UserResponse get(@RequestParam("id") String id) {
        return userService.getUser(UserHttpIds.parseText(id, "id")).map(UserResponse::from)
                .orElseThrow(() -> new BusinessException(SystemErrorCodes.USER_NOT_FOUND));
    }

    /** 分页查询，可按部门/状态/关键字过滤。 */
    @GetMapping("/page")
    @PreAuthorize("@permission.hasPermission('system:user:query')")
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
    public UserMutationResponse updatePassword(@Valid @RequestBody UserPasswordRequest request) {
        userService.updateOwnPassword(request.oldPassword(), request.newPassword());
        return new UserMutationResponse(true);
    }

    /** 强制下线指定用户，吊销其全部会话。 */
    @DeleteMapping("/delete-token")
    @PreAuthorize("@permission.hasPermission('system:user:delete-token')")
    public UserMutationResponse deleteToken(@RequestParam("userId") String userId) {
        userService.revokeUserTokens(UserHttpIds.parseText(userId, "userId"));
        return new UserMutationResponse(true);
    }
}

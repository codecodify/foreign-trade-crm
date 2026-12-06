package com.codecodify.crm.core.modules.system.datapermission.adapter.api;

import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.system.api.auth.CurrentUserAccessor;
import com.codecodify.crm.core.modules.system.api.auth.LoginUser;
import com.codecodify.crm.core.modules.system.api.datapermission.BizMemberAddCommand;
import com.codecodify.crm.core.modules.system.api.datapermission.BizMemberDto;
import com.codecodify.crm.core.modules.system.api.datapermission.DataPermissionApi;
import com.codecodify.crm.core.modules.system.api.datapermission.DataScopeDto;
import com.codecodify.crm.core.modules.system.api.datapermission.ResourcePermissionContext;
import com.codecodify.crm.core.modules.system.datapermission.application.BizMemberService;
import com.codecodify.crm.core.modules.system.datapermission.application.DataScopeResolver;
import com.codecodify.crm.core.modules.system.datapermission.application.SystemExecutionContext;
import com.codecodify.crm.core.modules.system.datapermission.application.dto.ResolvedDataScope;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

/** System 对外数据权限与记录协作成员接口实现。 */
@Service
@RequiredArgsConstructor
public class DataPermissionApiImpl implements DataPermissionApi {

    private static final int OWNER_LEVEL = 0;

    private final CurrentUserAccessor currentUserAccessor;
    private final DataScopeResolver dataScopeResolver;
    private final BizMemberService bizMemberService;

    @Override
    public void checkReadPermission(ResourcePermissionContext resource, String permission) {
        checkPermission(resource, permission, false);
    }

    @Override
    public void checkWritePermission(ResourcePermissionContext resource, String permission) {
        checkPermission(resource, permission, true);
    }

    @Override
    public DataScopeDto resolveDataScope(String permission) {
        if (permission == null || permission.isBlank()) {
            throw new InvalidParameterException("permission 不能为空");
        }
        ResolvedDataScope scope = dataScopeResolver.resolve(currentUserAccessor.getCurrentUser().orElse(null), permission);
        return new DataScopeDto(scope.permitted(), scope.allAccess(), scope.deptIds(), scope.currentUserId());
    }

    @Override
    public void runWithSystemBypass(Set<String> allowedBizTypes, Runnable action) {
        SystemExecutionContext.runWithBypass(allowedBizTypes, action);
    }

    @Override
    public <T> T callWithSystemBypass(Set<String> allowedBizTypes, Supplier<T> action) {
        return SystemExecutionContext.callWithBypass(allowedBizTypes, action);
    }

    @Override
    public void addMember(BizMemberAddCommand command) {
        if (command == null) {
            throw new InvalidParameterException("command 不能为空");
        }
        bizMemberService.addMember(command.bizType(), command.bizId(), command.userId(), command.permissionLevel());
    }

    @Override
    public void removeMember(String bizType, long bizId, long userId) {
        bizMemberService.removeMember(bizType, bizId, userId);
    }

    @Override
    public List<BizMemberDto> getMembers(String bizType, long bizId) {
        return bizMemberService.getMembers(bizType, bizId).stream()
                .map(item -> new BizMemberDto(item.userId(), item.permissionLevel()))
                .toList();
    }

    @Override
    public Integer getMyPermissionLevel(ResourcePermissionContext resource) {
        if (resource == null) {
            throw new InvalidParameterException("resource 不能为空");
        }
        Optional<LoginUser> currentUser = currentUserAccessor.getCurrentUser();
        if (currentUser.isEmpty() || currentUser.get().passwordChangeRequired()) {
            return null;
        }
        LoginUser user = currentUser.get();
        if (Objects.equals(resource.ownerUserId(), user.id())) {
            return OWNER_LEVEL;
        }
        return bizMemberService.findPermissionLevel(resource.bizType(), resource.bizId(), user.id())
                .orElse(null);
    }

    private void checkPermission(ResourcePermissionContext resource, String permission, boolean writeRequired) {
        if (resource == null) {
            throw new InvalidParameterException("resource 不能为空");
        }
        if (permission == null || permission.isBlank()) {
            throw new InvalidParameterException("permission 不能为空");
        }
        Optional<LoginUser> currentUser = currentUserAccessor.getCurrentUser();
        if (currentUser.isEmpty()) {
            if (SystemExecutionContext.isBypassAllowedFor(resource.bizType())) {
                return;
            }
            throw new AccessDeniedException(writeRequired ? "未登录，无权修改该资源" : "未登录，无权访问该资源");
        }
        LoginUser user = currentUser.get();
        if (user.passwordChangeRequired()) {
            throw new AccessDeniedException("账号待改密，无权操作业务资源");
        }
        String trimmedPermission = permission.trim();
        ResolvedDataScope scope = dataScopeResolver.resolve(user, trimmedPermission);
        if (!scope.permitted()) {
            throw new AccessDeniedException("缺少功能权限：" + trimmedPermission);
        }
        if (scope.allAccess()) {
            return;
        }
        if (Objects.equals(resource.ownerUserId(), user.id())) {
            return;
        }
        if (resource.deptId() != null && scope.deptIds().contains(resource.deptId())) {
            return;
        }
        boolean allowedByMember = bizMemberService.findPermissionLevel(resource.bizType(), resource.bizId(), user.id())
                .filter(level -> level == BizMemberDto.READ_WRITE || (!writeRequired && level == BizMemberDto.READ_ONLY))
                .isPresent();
        if (allowedByMember) {
            return;
        }
        throw new AccessDeniedException(writeRequired ? "无权修改该业务资源" : "无权查看该业务资源");
    }
}

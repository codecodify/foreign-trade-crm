package com.codecodify.crm.core.modules.system.auth.application;

import com.codecodify.crm.core.modules.system.role.application.RolePermissionService;
import com.codecodify.crm.core.modules.system.support.transaction.SystemWriteTransactions;
import com.codecodify.crm.core.modules.system.user.application.UserApplicationService;
import com.codecodify.crm.core.modules.system.user.application.dto.UserCreateCommand;
import com.codecodify.crm.core.modules.system.user.application.port.UserQueryPort;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.util.Optional;

/**
 * 管理员初始化：初始密码由部署配置 {@code crm.system.security.admin-initial-password} 注入，
 * 不写入源码、迁移或文档。仅在配置了初始密码时运行；未配置（默认构建、正式包探针、
 * 未连库的装配测试）时不触碰数据库。单事务幂等建立 admin（BCrypt 哈希、
 * {@code password_change_required=true}、无部门）并绑定 BOSS。已有同名账号须已拥有有效
 * BOSS 授权，否则拒绝本次引导并提示部署者处理冲突。
 * Flyway 迁移先于本单例初始化完成，表已就绪。
 */
@Component
public class AdminProvisioningService implements SmartInitializingSingleton {

    private static final String ADMIN_USERNAME = "admin";
    private static final String ADMIN_NICKNAME = "管理员";
    private static final String BOSS_ROLE = "BOSS";

    private final SecurityProperties properties;
    private final UserApplicationService userService;
    private final UserQueryPort userQueries;
    private final RolePermissionService rolePermission;
    private final Clock clock;
    private final SystemWriteTransactions writeTransactions;

    public AdminProvisioningService(SecurityProperties properties, UserApplicationService userService,
                                    UserQueryPort userQueries, RolePermissionService rolePermission, Clock clock,
                                    SystemWriteTransactions writeTransactions) {
        this.properties = properties;
        this.userService = userService;
        this.userQueries = userQueries;
        this.rolePermission = rolePermission;
        this.clock = clock;
        this.writeTransactions = writeTransactions;
    }

    @Override
    public void afterSingletonsInstantiated() {
        if (!StringUtils.hasText(properties.getAdminInitialPassword())) {
            // 未配置初始密码：不自动初始化管理员，也不连接数据库。
            return;
        }
        writeTransactions.required(() -> {
            Optional<Long> existing = userQueries.findActiveIdByUsername(ADMIN_USERNAME);
            if (existing.isPresent()) {
                if (!rolePermission.getEnabledRoleCodes(existing.get()).contains(BOSS_ROLE)) {
                    throw new IllegalStateException("管理员初始化冲突：已有同名 admin 账号缺少有效 BOSS 授权");
                }
                return null;
            }
            long adminId = createAdmin();
            rolePermission.bindRoleByCode(adminId, BOSS_ROLE, 0L, clock.instant());
            return null;
        });
    }

    /** 建立 admin：初始密码取部署配置，待改密标志为真，操作者为系统（0）。 */
    private long createAdmin() {
        UserCreateCommand command = new UserCreateCommand(ADMIN_USERNAME, properties.getAdminInitialPassword(),
                ADMIN_NICKNAME, null, null, null, null, null, true, 0, null);
        return userService.createUser(command).id();
    }
}

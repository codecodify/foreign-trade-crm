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
 * 初始管理员初始化服务：初始密码从配置 {@code crm.system.security.admin-initial-password} 注入，
 * 不写入源码、迁移脚本或文档。仅在显式配置了初始密码时运行；未配置时（如默认构建、健康检查或未连库的装配测试）
 * 不操作数据库。初始化在同一事务内幂等创建 admin（设置强制首次改密、不分配部门）并绑定 BOSS 角色；
 * 若已存在同名 admin 但未持有有效 BOSS 授权，则中断启动并提示运维排查。
 * 依赖 Flyway 先完成建表与初始角色数据迁移。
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
            rolePermission.lockBossRole();
            Optional<Long> existing = userQueries.findActiveIdByUsername(ADMIN_USERNAME);
            if (existing.isPresent()) {
                if (userQueries.lockCredentialById(existing.get()).isEmpty()
                        || !rolePermission.getEnabledRoleCodes(existing.get()).contains(BOSS_ROLE)) {
                    throw new IllegalStateException("管理员初始化冲突：已有同名 admin 账号缺少有效 BOSS 授权");
                }
                return null;
            }
            long adminId = createAdmin();
            if (userQueries.lockCredentialById(adminId).isEmpty()) {
                throw new IllegalStateException("管理员初始化失败：新建 admin 未能锁定");
            }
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

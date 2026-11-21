package com.codecodify.crm.core.modules.system.auth.support;

import org.springframework.core.env.Environment;

import java.net.URI;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;
import javax.sql.DataSource;

/**
 * 本次 AuthIT/RoleIT 对新建库的所有权；不复用已有库，不以库名前缀代替实际连接检查。
 * 清理保留预置角色/菜单种子与部署初始化的 admin，仅清除本次测试产生的用户、会话、
 * 登录日志与授权关联，确保同一上下文内后续场景可复用种子。
 */
final class AuthTestDatabase {

    private static final Object CREATE_LOCK = new Object();
    /** 仅记住本进程新建成功的库，供第二个 Spring 上下文复用；进程外已有库仍然拒绝。 */
    private static final Map<String, AuthTestDatabase> createdByThisJvm = new HashMap<>();

    private final Settings settings;
    private final String serverId;

    AuthTestDatabase(Settings settings, String serverId) {
        this.settings = settings;
        this.serverId = serverId;
    }

    static AuthTestDatabase create(Environment environment) {
        Settings settings = Settings.from(environment);
        synchronized (CREATE_LOCK) {
            AuthTestDatabase existing = createdByThisJvm.get(settings.database());
            if (existing != null) {
                try (var connection = DriverManager.getConnection(settings.url(), settings.username(), settings.password())) {
                    existing.verify(connection);
                    return existing;
                } catch (SQLException exception) {
                    throw new IllegalStateException("无法复用本次进程已新建的认证测试库", exception);
                }
            }
            String serverId;
            try (var connection = DriverManager.getConnection(settings.adminUrl(), settings.username(), settings.password());
                 var statement = connection.createStatement()) {
                serverId = serverId(connection);
                // 故意不用 IF NOT EXISTS：已有库不属于本次测试，必须在 Flyway 前拒绝。
                statement.executeUpdate("CREATE DATABASE `" + settings.database()
                        + "` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
            } catch (SQLException exception) {
                throw new IllegalStateException("无法新建专用测试库；请使用此前不存在的 crm_auth_it_ 库名", exception);
            }
            var owned = new AuthTestDatabase(settings, serverId);
            try (var connection = DriverManager.getConnection(settings.url(), settings.username(), settings.password())) {
                owned.verify(connection);
                createdByThisJvm.put(settings.database(), owned);
                owned.dropWhenJvmExits();
                return owned;
            } catch (SQLException | RuntimeException exception) {
                owned.dropAfterInitializationFailure(exception);
                throw new IllegalStateException("专用测试库的实际连接校验失败", exception);
            }
        }
    }

    void verify(DataSource dataSource) {
        try (var connection = dataSource.getConnection()) {
            verify(connection);
        } catch (SQLException exception) {
            throw new IllegalStateException("无法验证专用测试库连接", exception);
        }
    }

    void verify(Connection connection) throws SQLException {
        try (var statement = connection.createStatement();
             var rows = statement.executeQuery("SELECT DATABASE(), @@server_uuid")) {
            if (!rows.next() || !settings.database().equals(rows.getString(1)) || !serverId.equals(rows.getString(2))) {
                throw new IllegalStateException("拒绝访问非本次拥有的认证测试库");
            }
        }
    }

    void verifySchema(String schema) {
        if (schema != null && !schema.isEmpty() && !settings.database().equals(schema)) {
            throw new IllegalStateException("Flyway schema 必须属于本次认证测试库");
        }
    }

    /** 同一物理连接内复查所有权后清理本次测试数据，保留角色/菜单种子与 admin。 */
    void cleanup(DataSource dataSource) throws SQLException {
        try (var connection = dataSource.getConnection()) {
            verify(connection);
            try (var statement = connection.createStatement()) {
                statement.executeUpdate("DELETE FROM sys_user_token");
                statement.executeUpdate("DELETE FROM sys_login_log");
                statement.executeUpdate("DELETE FROM sys_biz_member");
                statement.executeUpdate("DELETE FROM sys_role_dept");
                statement.executeUpdate("DELETE FROM sys_user_role WHERE user_id NOT IN (SELECT id FROM sys_user WHERE username = 'admin')");
                statement.executeUpdate("""
                        DELETE FROM sys_user_role
                        WHERE user_id IN (SELECT id FROM sys_user WHERE username = 'admin')
                          AND role_id NOT IN (SELECT id FROM sys_role WHERE code = 'BOSS' AND deleted_millis = 0)
                        """);
                statement.executeUpdate("DELETE FROM sys_user WHERE username <> 'admin'");
                statement.executeUpdate("UPDATE sys_user SET status = 0, password_change_required = 1 WHERE username = 'admin'");
                statement.executeUpdate("DELETE FROM sys_dept WHERE id <> 100");
                // 先删非种子行，再恢复种子，避免逻辑删除历史与活跃行抢同一个唯一键。
                statement.executeUpdate("DELETE FROM sys_role_menu WHERE id NOT BETWEEN 1 AND 23");
                statement.executeUpdate("DELETE FROM sys_menu WHERE id NOT BETWEEN 1 AND 23");
                statement.executeUpdate("DELETE FROM sys_role WHERE id NOT BETWEEN 1 AND 5");
                statement.executeUpdate("""
                        UPDATE sys_role
                        SET name = CASE id
                                WHEN 1 THEN '老板' WHEN 2 THEN '业务主管' WHEN 3 THEN '业务员'
                                WHEN 4 THEN '跟单' WHEN 5 THEN '财务' END,
                            data_scope = CASE id WHEN 1 THEN 1 WHEN 2 THEN 4 WHEN 5 THEN 1 ELSE 5 END,
                            sort = id, status = 0, deleted_millis = 0
                        WHERE id BETWEEN 1 AND 5
                        """);
                statement.executeUpdate("UPDATE sys_menu SET status = 0, deleted_millis = 0 WHERE id BETWEEN 1 AND 23");
                statement.executeUpdate("UPDATE sys_role_menu SET deleted_millis = 0 WHERE id BETWEEN 1 AND 23");
            }
        }
    }

    /** 测试进程退出时删除本次新建的库；AuthIT 与 RolePermissionIT 共用此库，不能在单个测试类结束时删除。 */
    private void dropWhenJvmExits() {
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try (var connection = DriverManager.getConnection(settings.adminUrl(), settings.username(), settings.password());
                 var statement = connection.createStatement()) {
                if (!serverId.equals(serverId(connection))) {
                    throw new IllegalStateException("测试服务器身份发生变化，拒绝删除 " + settings.database());
                }
                statement.execute("SET SESSION lock_wait_timeout = 10");
                statement.executeUpdate("DROP DATABASE IF EXISTS `" + settings.database() + "`");
            } catch (SQLException | RuntimeException exception) {
                System.err.println("认证测试库 " + settings.database() + " 未能删除：" + exception.getMessage());
            }
        }, "drop-" + settings.database()));
    }

    private void dropAfterInitializationFailure(Exception failure) {
        try (var connection = DriverManager.getConnection(settings.adminUrl(), settings.username(), settings.password());
             var statement = connection.createStatement()) {
            if (!serverId.equals(serverId(connection))) {
                throw new IllegalStateException("测试服务器身份发生变化，拒绝清理");
            }
            statement.executeUpdate("DROP DATABASE `" + settings.database() + "`");
        } catch (SQLException | RuntimeException cleanupFailure) {
            failure.addSuppressed(cleanupFailure);
        }
    }

    private static String serverId(Connection connection) throws SQLException {
        try (var statement = connection.createStatement(); var rows = statement.executeQuery("SELECT @@server_uuid")) {
            if (!rows.next()) {
                throw new IllegalStateException("无法读取测试服务器身份");
            }
            return rows.getString(1);
        }
    }

    record Settings(String database, String url, String adminUrl, String username, String password) {

        static Settings from(Environment environment) {
            String database = environment.getProperty("crm.auth-it.database");
            if (database == null || !database.matches("crm_auth_it_[a-z0-9_]{1,52}")) {
                throw new IllegalArgumentException("必须显式指定本次新建的 crm_auth_it_ 专用测试库");
            }
            String url = environment.getRequiredProperty("spring.datasource.url");
            if (!url.startsWith("jdbc:mysql://")) {
                throw new IllegalArgumentException("测试只接受单地址 jdbc:mysql:// URL");
            }
            URI uri = URI.create(url.substring("jdbc:".length()));
            if (uri.getHost() == null || uri.getRawUserInfo() != null || uri.getRawFragment() != null
                    || !("/" + database).equals(uri.getRawPath())) {
                throw new IllegalArgumentException("实际数据源 URL 必须指向指定的专用测试库");
            }
            String adminUrl = "jdbc:mysql://" + uri.getRawAuthority() + "/"
                    + (uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery());
            return new Settings(database, url, adminUrl,
                    environment.getProperty("spring.datasource.username", "root"),
                    environment.getProperty("spring.datasource.password", ""));
        }
    }
}

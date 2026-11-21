package com.codecodify.crm.core.modules.system.user.support;

import org.springframework.core.env.Environment;

import java.net.URI;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import javax.sql.DataSource;

/** 本次 UserIT 对新建库的所有权；不复用已有库，不以库名前缀代替实际连接检查。 */
final class UserTestDatabase {

    private final Settings settings;
    private final String serverId;

    UserTestDatabase(Settings settings, String serverId) {
        this.settings = settings;
        this.serverId = serverId;
    }

    static UserTestDatabase create(Environment environment) {
        Settings settings = Settings.from(environment);
        String serverId;
        try (var connection = DriverManager.getConnection(settings.adminUrl(), settings.username(), settings.password());
             var statement = connection.createStatement()) {
            serverId = serverId(connection);
            // 故意不用 IF NOT EXISTS：已有库不属于本次测试，必须在 Flyway 前拒绝。
            statement.executeUpdate("CREATE DATABASE `" + settings.database()
                    + "` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
        } catch (SQLException exception) {
            throw new IllegalStateException("无法新建专用测试库；请使用此前不存在的 crm_user_it_ 库名", exception);
        }
        var owned = new UserTestDatabase(settings, serverId);
        try (var connection = DriverManager.getConnection(settings.url(), settings.username(), settings.password())) {
            owned.verify(connection);
            owned.dropWhenJvmExits();
            return owned;
        } catch (SQLException | RuntimeException exception) {
            owned.dropAfterInitializationFailure(exception);
            throw new IllegalStateException("专用测试库的实际连接校验失败", exception);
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
                throw new IllegalStateException("拒绝访问非本次拥有的用户测试库");
            }
        }
    }

    void verifySchema(String schema) {
        if (schema != null && !schema.isEmpty() && !settings.database().equals(schema)) {
            throw new IllegalStateException("Flyway schema 必须属于本次用户测试库");
        }
    }

    void cleanup(DataSource dataSource) throws SQLException {
        try (var connection = dataSource.getConnection()) {
            // 验证和清理必须复用同一物理连接，不能先验证一个连接再在另一个连接删除。
            verify(connection);
            try (var statement = connection.createStatement()) {
                statement.executeUpdate("DELETE FROM sys_user");
                statement.executeUpdate("DELETE FROM sys_dept WHERE id <> 100");
            }
        }
    }

    /** 测试进程退出时删除本次新建的库。 */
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
                System.err.println("用户测试库 " + settings.database() + " 未能删除：" + exception.getMessage());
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
            String database = environment.getProperty("crm.user-it.database");
            if (database == null || !database.matches("crm_user_it_[a-z0-9_]{1,52}")) {
                throw new IllegalArgumentException("必须显式指定本次新建的 crm_user_it_ 专用测试库");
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

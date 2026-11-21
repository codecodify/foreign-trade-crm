package com.codecodify.crm.core.server;

import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.test.context.support.TestPropertySourceUtils;

import java.sql.DriverManager;
import java.sql.SQLException;

/** 角色 HTTP 测试独立建库，既有同名库会在 Flyway 与管理员初始化前被拒绝。 */
final class RoleHttpItDatabaseBoundary implements ApplicationContextInitializer<ConfigurableApplicationContext> {

    private static final String AUTH_PREFIX = "crm_auth_it_";

    @Override
    public void initialize(ConfigurableApplicationContext context) {
        var environment = context.getEnvironment();
        String authDatabase = environment.getProperty("crm.auth-it.database");
        if (authDatabase == null || !authDatabase.matches(AUTH_PREFIX + "[a-z0-9_]{1,52}")) {
            throw new IllegalArgumentException("角色 HTTP IT 必须指定本次的 crm_auth_it_ 专用测试库");
        }
        var uri = CoreItDatabaseBoundary.requireDatabaseUrl(
                environment.getRequiredProperty("crm.auth-it.url"), authDatabase);
        String database = "crm_role_it_" + authDatabase.substring(AUTH_PREFIX.length());
        String baseUrl = "jdbc:mysql://" + uri.getRawAuthority() + "/";
        String options = uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery();
        String serverId;
        try (var connection = DriverManager.getConnection(baseUrl + options,
                environment.getRequiredProperty("spring.datasource.username"),
                environment.getRequiredProperty("spring.datasource.password"));
             var statement = connection.createStatement()) {
            try (var rows = statement.executeQuery("SELECT @@server_uuid")) {
                if (!rows.next()) {
                    throw new IllegalStateException("无法读取角色 HTTP 测试服务器身份");
                }
                serverId = rows.getString(1);
            }
            statement.executeUpdate("CREATE DATABASE `" + database
                    + "` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
        } catch (SQLException exception) {
            throw new IllegalStateException("无法新建角色 HTTP 专用测试库 " + database, exception);
        }

        CoreItDatabaseBoundary.dropDatabaseWhenJvmExits(baseUrl + options,
                environment.getRequiredProperty("spring.datasource.username"),
                environment.getRequiredProperty("spring.datasource.password"), database, serverId);
        TestPropertySourceUtils.addInlinedPropertiesToEnvironment(context,
                "spring.datasource.url=" + baseUrl + database + options);
        CoreItDatabaseBoundary.verifyBeforeMigration(context, database, serverId);
    }
}

package com.codecodify.crm.core.server;

import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.test.context.support.TestPropertySourceUtils;

import java.net.URI;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * 客户模块真实 MySQL 集成测试独立建库初始化器。
 * 支持显式指定 crm.customer-it.database（crm_customer_it_*），或从本次 crm.auth-it.database / crm.test.database 自动派生全新测试库，
 * 拒绝连入开发库 crm 或复用已存在库，并在 JVM 退出时自动清理。
 */
final class CustomerItDatabaseBoundary implements ApplicationContextInitializer<ConfigurableApplicationContext> {

    private static final String CUSTOMER_PREFIX = "crm_customer_it_";
    private static final String AUTH_PREFIX = "crm_auth_it_";
    private static final String DEPT_PREFIX = "crm_dept_it_";

    @Override
    public void initialize(ConfigurableApplicationContext context) {
        ConfigurableEnvironment environment = context.getEnvironment();
        String database = resolveTargetDatabase(environment);
        URI templateUri = resolveTemplateUri(environment);
        String baseUrl = "jdbc:mysql://" + templateUri.getRawAuthority() + "/";
        String options = templateUri.getRawQuery() == null ? "" : "?" + templateUri.getRawQuery();
        String serverId;
        try (var connection = DriverManager.getConnection(baseUrl + options,
                environment.getRequiredProperty("spring.datasource.username"),
                environment.getRequiredProperty("spring.datasource.password"));
             var statement = connection.createStatement()) {
            try (var rows = statement.executeQuery("SELECT @@server_uuid")) {
                if (!rows.next()) {
                    throw new IllegalStateException("无法读取客户 IT 测试服务器身份");
                }
                serverId = rows.getString(1);
            }
            statement.executeUpdate("CREATE DATABASE `" + database
                    + "` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
        } catch (SQLException exception) {
            throw new IllegalStateException("无法新建客户专用测试库 " + database, exception);
        }

        CoreItDatabaseBoundary.dropDatabaseWhenJvmExits(baseUrl + options,
                environment.getRequiredProperty("spring.datasource.username"),
                environment.getRequiredProperty("spring.datasource.password"), database, serverId);
        TestPropertySourceUtils.addInlinedPropertiesToEnvironment(context,
                "spring.datasource.url=" + baseUrl + database + options);
        CoreItDatabaseBoundary.verifyBeforeMigration(context, database, serverId);
    }

    private static String resolveTargetDatabase(ConfigurableEnvironment environment) {
        String explicit = environment.getProperty("crm.customer-it.database");
        if (explicit != null && !explicit.isBlank()) {
            if (!explicit.matches(CUSTOMER_PREFIX + "[a-z0-9_]{1,48}")) {
                throw new IllegalArgumentException("crm.customer-it.database 必须匹配 crm_customer_it_ 前缀");
            }
            return explicit;
        }
        String authDb = environment.getProperty("crm.auth-it.database");
        if (authDb != null && authDb.matches(AUTH_PREFIX + "[a-z0-9_]{1,48}")) {
            return CUSTOMER_PREFIX + authDb.substring(AUTH_PREFIX.length());
        }
        String deptDb = environment.getProperty("crm.test.database");
        if (deptDb != null && deptDb.matches(DEPT_PREFIX + "[a-z0-9_]{1,48}")) {
            return CUSTOMER_PREFIX + deptDb.substring(DEPT_PREFIX.length());
        }
        throw new IllegalArgumentException("客户 IT 必须指定 crm.customer-it.database 或 crm.auth-it.database / crm.test.database");
    }

    private static URI resolveTemplateUri(ConfigurableEnvironment environment) {
        String explicitUrl = environment.getProperty("crm.customer-it.url");
        String explicitDb = environment.getProperty("crm.customer-it.database");
        if (explicitUrl != null && !explicitUrl.isBlank() && explicitDb != null && !explicitDb.isBlank()) {
            return CoreItDatabaseBoundary.requireDatabaseUrl(explicitUrl, explicitDb);
        }
        String authUrl = environment.getProperty("crm.auth-it.url");
        String authDb = environment.getProperty("crm.auth-it.database");
        if (authUrl != null && !authUrl.isBlank() && authDb != null && !authDb.isBlank()) {
            return CoreItDatabaseBoundary.requireDatabaseUrl(authUrl, authDb);
        }
        String defaultUrl = environment.getRequiredProperty("spring.datasource.url");
        String testDb = environment.getRequiredProperty("crm.test.database");
        return CoreItDatabaseBoundary.requireDatabaseUrl(defaultUrl, testDb);
    }
}

package com.codecodify.crm.core.server;

import org.flywaydb.core.Flyway;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;

import java.net.URI;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import javax.sql.DataSource;

/** Server 真实 IT 只消费已由本次 System IT 建立的专用库，在 Flyway 前检查实际连接。 */
final class CoreItDatabaseBoundary implements ApplicationContextInitializer<ConfigurableApplicationContext> {

    @Override
    public void initialize(ConfigurableApplicationContext context) {
        var environment = context.getEnvironment();
        String database = environment.getProperty("crm.test.database");
        if (database == null || !database.matches("crm_dept_it_[a-z0-9_]{1,52}")) {
            throw new IllegalArgumentException("必须显式指定本次的 crm_dept_it_ 专用测试库");
        }
        var uri = requireDatabaseUrl(environment.getRequiredProperty("spring.datasource.url"), database);
        dropDatabaseWhenJvmExits(adminUrl(uri), environment.getRequiredProperty("spring.datasource.username"),
                environment.getRequiredProperty("spring.datasource.password"), database, null);
        verifyBeforeMigration(context, database, null);
    }

    static URI requireDatabaseUrl(String url, String database) {
        if (!url.startsWith("jdbc:mysql://")) {
            throw new IllegalArgumentException("Server IT 只接受单地址 MySQL URL");
        }
        URI uri = URI.create(url.substring("jdbc:".length()));
        if (uri.getHost() == null || uri.getRawUserInfo() != null || uri.getRawFragment() != null
                || !("/" + database).equals(uri.getRawPath())) {
            throw new IllegalArgumentException("Server IT 实际 URL 必须指向指定测试库");
        }
        return uri;
    }

    /**
     * 测试进程退出时删除本次使用的专用库。crm_dept_it_ 库由系统模块的 DeptIT 新建、服务端 IT 消费，
     * 因此由服务端进程负责删除；传入 serverId 时，删除前还要确认仍是同一台测试服务器。
     */
    static void dropDatabaseWhenJvmExits(String adminUrl, String username, String password, String database,
                                         String serverId) {
        if (!database.matches("crm_(dept|role|customer)_it_[a-z0-9_]{1,52}")) {
            throw new IllegalArgumentException("只能删除本次 IT 使用的专用测试库：" + database);
        }
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try (var connection = DriverManager.getConnection(adminUrl, username, password);
                 var statement = connection.createStatement()) {
                if (serverId != null && !serverId.equals(serverUuid(connection))) {
                    throw new IllegalStateException("测试服务器身份已变化，拒绝删除 " + database);
                }
                statement.execute("SET SESSION lock_wait_timeout = 10");
                statement.executeUpdate("DROP DATABASE IF EXISTS `" + database + "`");
            } catch (SQLException | RuntimeException exception) {
                System.err.println("专用测试库 " + database + " 未能删除：" + exception.getMessage());
            }
        }, "drop-" + database));
    }

    static String adminUrl(URI uri) {
        return "jdbc:mysql://" + uri.getRawAuthority() + "/"
                + (uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery());
    }

    static String serverUuid(Connection connection) throws SQLException {
        try (var statement = connection.createStatement(); var rows = statement.executeQuery("SELECT @@server_uuid")) {
            if (!rows.next()) {
                throw new IllegalStateException("无法读取测试服务器身份");
            }
            return rows.getString(1);
        }
    }

    static void verifyBeforeMigration(ConfigurableApplicationContext context, String database, String serverId) {
        context.getBeanFactory().addBeanPostProcessor(new BeanPostProcessor() {
            @Override
            public Object postProcessAfterInitialization(Object bean, String beanName) {
                if (bean instanceof DataSource dataSource) {
                    verify(dataSource, database, serverId);
                }
                if (bean instanceof Flyway flyway) {
                    verifySchema(flyway.getConfiguration().getDefaultSchema(), database);
                    for (String schema : flyway.getConfiguration().getSchemas()) {
                        verifySchema(schema, database);
                    }
                    verify(flyway.getConfiguration().getDataSource(), database, serverId);
                }
                return bean;
            }
        });
    }

    private static void verify(DataSource dataSource, String database, String serverId) {
        try (var connection = dataSource.getConnection(); var statement = connection.createStatement();
             var rows = statement.executeQuery("SELECT DATABASE(), @@server_uuid")) {
            if (!rows.next() || !database.equals(rows.getString(1))
                    || (serverId != null && !serverId.equals(rows.getString(2)))) {
                throw new IllegalStateException("Server IT 拒绝访问非预期测试库");
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Server IT 无法验证实际数据库", exception);
        }
    }

    static void verifySchema(String schema, String database) {
        if (schema != null && !schema.isEmpty() && !schema.equals(database)) {
            throw new IllegalStateException("Server IT 的 Flyway schema 与测试库不一致");
        }
    }
}

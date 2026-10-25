package com.codecodify.crm.core.server;

import org.flywaydb.core.Flyway;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;

import java.net.URI;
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
        String url = environment.getRequiredProperty("spring.datasource.url");
        if (!url.startsWith("jdbc:mysql://")) {
            throw new IllegalArgumentException("Server IT 只接受单地址 MySQL URL");
        }
        URI uri = URI.create(url.substring("jdbc:".length()));
        if (uri.getHost() == null || uri.getRawUserInfo() != null || uri.getRawFragment() != null
                || !("/" + database).equals(uri.getRawPath())) {
            throw new IllegalArgumentException("Server IT 实际 URL 必须指向指定测试库");
        }
        context.getBeanFactory().addBeanPostProcessor(new BeanPostProcessor() {
            @Override
            public Object postProcessAfterInitialization(Object bean, String beanName) {
                if (bean instanceof DataSource dataSource) {
                    verify(dataSource, database);
                }
                if (bean instanceof Flyway flyway) {
                    verifySchema(flyway.getConfiguration().getDefaultSchema(), database);
                    for (String schema : flyway.getConfiguration().getSchemas()) {
                        verifySchema(schema, database);
                    }
                    verify(flyway.getConfiguration().getDataSource(), database);
                }
                return bean;
            }
        });
    }

    static void verify(DataSource dataSource, String database) {
        try (var connection = dataSource.getConnection(); var statement = connection.createStatement();
             var rows = statement.executeQuery("SELECT DATABASE()")) {
            if (!rows.next() || !database.equals(rows.getString(1))) {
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

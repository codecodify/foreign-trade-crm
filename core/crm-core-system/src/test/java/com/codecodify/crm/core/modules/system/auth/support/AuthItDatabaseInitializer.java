package com.codecodify.crm.core.modules.system.auth.support;

import org.flywaydb.core.Flyway;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;

import javax.sql.DataSource;

/**
 * 在 Flyway 与业务 Bean 初始化前新建并验证本次专用测试库（crm_auth_it_）。
 * 凭据从运行环境继承；不使用与实际数据源无关的第二套服务器 URL。
 */
public class AuthItDatabaseInitializer implements ApplicationContextInitializer<ConfigurableApplicationContext> {

    @Override
    public void initialize(ConfigurableApplicationContext context) {
        var owned = AuthTestDatabase.create(context.getEnvironment());
        context.getBeanFactory().registerSingleton("ownedAuthTestDatabase", owned);
        context.getBeanFactory().addBeanPostProcessor(new BeanPostProcessor() {
            @Override
            public Object postProcessAfterInitialization(Object bean, String beanName) {
                if (bean instanceof DataSource dataSource) {
                    owned.verify(dataSource);
                }
                if (bean instanceof Flyway flyway) {
                    owned.verifySchema(flyway.getConfiguration().getDefaultSchema());
                    for (String schema : flyway.getConfiguration().getSchemas()) {
                        owned.verifySchema(schema);
                    }
                    owned.verify(flyway.getConfiguration().getDataSource());
                }
                return bean;
            }
        });
    }
}

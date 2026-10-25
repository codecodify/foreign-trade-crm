package com.codecodify.crm.testing.system;

import com.codecodify.crm.core.modules.system.SystemModuleConfiguration;
import com.codecodify.crm.core.modules.system.dept.domain.repository.DeptRepository;
import com.codecodify.crm.core.modules.system.dept.infrastructure.persistence.DeptMapper;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;

/** 独立宿主仅选择 System 模块，不能被测试类路径中的部门启动配置影响。 */
@SpringBootTest(classes = SystemModuleIsolationTest.IndependentHost.class,
        webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
        "spring.datasource.url=jdbc:mysql://127.0.0.1:1/system_isolation?connectTimeout=250&socketTimeout=250",
        "spring.datasource.username=isolation-check", "spring.datasource.password=isolation-check",
        "spring.flyway.enabled=false", "spring.sql.init.mode=never"})
class SystemModuleIsolationTest {
    @Autowired
    ApplicationContext context;

    @Test
    void unselectedDepartmentTestBootstrapIsNotRegistered() {
        assertThat(context.getBeansOfType(DeptItApplication.class)).isEmpty();
        assertThat(context.getBeansOfType(SystemModuleConfiguration.class)).hasSize(1);
        assertThat(context.getBeansOfType(DeptRepository.class)).containsOnlyKeys("deptPersistenceAdapter");
        assertThat(context.getBeansOfType(DeptMapper.class)).containsOnlyKeys("deptMapper");
        assertThat(context.getBean(HikariDataSource.class).isRunning()).isFalse();
    }

    @Configuration(proxyBeanMethods = false)
    @EnableAutoConfiguration
    @Import(SystemModuleConfiguration.class)
    static class IndependentHost {
    }
}

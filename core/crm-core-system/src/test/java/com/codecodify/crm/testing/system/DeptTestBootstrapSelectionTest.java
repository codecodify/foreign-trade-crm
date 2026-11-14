package com.codecodify.crm.testing.system;

import com.codecodify.crm.core.modules.system.SystemModuleConfiguration;
import com.codecodify.crm.core.modules.system.dept.infrastructure.persistence.DeptMapper;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;

/** 验证移出扫描包外的部门测试启动类，仍可通过显式 classes 参数独立加载。 */
@SpringBootTest(classes = DeptItApplication.class, webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {
                "spring.datasource.url=jdbc:mysql://127.0.0.1:1/dept_bootstrap?connectTimeout=250&socketTimeout=250",
                "spring.datasource.username=bootstrap-check", "spring.datasource.password=bootstrap-check",
                "spring.flyway.enabled=false", "spring.sql.init.mode=never"})
class DeptTestBootstrapSelectionTest {
    @Autowired
    ApplicationContext context;

    @Test
    void explicitlySelectedDepartmentTestBootstrapRemainsAvailable() {
        assertThat(context.getBeansOfType(DeptItApplication.class)).hasSize(1);
        assertThat(context.getBeansOfType(SystemModuleConfiguration.class)).hasSize(1);
        assertThat(context.getBeansOfType(DeptMapper.class)).containsOnlyKeys("deptMapper");
        assertThat(context.getBean(HikariDataSource.class).isRunning()).isFalse();
    }
}

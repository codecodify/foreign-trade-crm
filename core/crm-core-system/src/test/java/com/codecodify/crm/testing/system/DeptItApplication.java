package com.codecodify.crm.testing.system;

import com.codecodify.crm.core.modules.system.SystemModuleConfiguration;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.annotation.Import;

/**
 * DeptIT 的最小应用装配：数据源、MyBatis-Plus 与 Flyway 走测试类路径自动装配，
 * 位于 System 组件扫描包外，仅通过显式 classes 选择；System 业务由模块配置导入。
 * 不引入 Composition（System 不得反向依赖）。
 */
@SpringBootConfiguration(proxyBeanMethods = false)
@EnableAutoConfiguration
@Import(SystemModuleConfiguration.class)
public class DeptItApplication {
}

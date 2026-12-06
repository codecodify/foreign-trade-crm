package com.codecodify.crm.core.composition.support.demo;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/**
 * 可选演示示例数据装配配置：默认关闭，仅当 {@code crm.demo.seed.enabled=true} 时启用。
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "crm.demo.seed", name = "enabled", havingValue = "true")
@Import(DemoDataSeeder.class)
public class DemoSeedConfiguration {
}

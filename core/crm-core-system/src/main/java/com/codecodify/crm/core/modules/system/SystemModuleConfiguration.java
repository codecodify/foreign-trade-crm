package com.codecodify.crm.core.modules.system;

import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@ComponentScan(basePackageClasses = SystemModuleConfiguration.class)
public class SystemModuleConfiguration {
}

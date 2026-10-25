package com.codecodify.crm.core.composition;

import com.codecodify.crm.core.composition.support.persistence.MybatisPlusConfiguration;
import com.codecodify.crm.core.modules.system.SystemModuleConfiguration;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

@Configuration(proxyBeanMethods = false)
@Import({SystemModuleConfiguration.class, MybatisPlusConfiguration.class})
public class CrmCoreConfiguration {
}

package com.codecodify.crm.core.unselected;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** 用于验证仅在类路径中出现的配置不会被全包扫描自动装配。 */
@Configuration(proxyBeanMethods = false)
public class UnselectedConfiguration {

    @Bean
    public String unselectedMarker() {
        return "must-not-be-registered";
    }
}

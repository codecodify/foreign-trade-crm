package com.codecodify.crm.core.composition.unselected;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** 普通配置负例：Composition 中存在的配置不因类路径可见就被自动启用。 */
@Configuration(proxyBeanMethods = false)
public class UnselectedCompositionConfiguration {
    @Bean
    public String unselectedCompositionMarker() {
        return "must-be-explicitly-imported";
    }
}

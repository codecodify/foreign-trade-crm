package com.codecodify.crm.core.modules.system;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

@TestConfiguration(proxyBeanMethods = false)
public class SystemTestConfiguration {

    @Bean
    public String systemTestOnlyMarker() {
        return "system-test-only";
    }
}

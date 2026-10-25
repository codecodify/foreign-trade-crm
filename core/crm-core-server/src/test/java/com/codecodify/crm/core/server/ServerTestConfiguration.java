package com.codecodify.crm.core.server;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

@TestConfiguration(proxyBeanMethods = false)
public class ServerTestConfiguration {

    @Bean
    public String serverTestOnlyMarker() {
        return "server-test-only";
    }
}

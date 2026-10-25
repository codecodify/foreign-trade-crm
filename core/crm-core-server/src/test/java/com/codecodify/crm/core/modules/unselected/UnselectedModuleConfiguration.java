package com.codecodify.crm.core.modules.unselected;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** 普通配置负例：System 组件扫描不能越过本域，自动选择相邻模块。 */
@Configuration(proxyBeanMethods = false)
public class UnselectedModuleConfiguration {
    @Bean
    public String unselectedModuleMarker() {
        return "must-be-explicitly-imported";
    }
}

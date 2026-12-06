package com.codecodify.crm.core.modules.statistics;

import org.springframework.boot.context.TypeExcludeFilter;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FilterType;

/**
 * Statistics 模块显式装配配置入口。
 * 看板没有自己的业务表与 Mapper，只汇总各业务域的只读 API；组件扫描限于本模块根包并保留 {@link TypeExcludeFilter}。
 */
@Configuration(proxyBeanMethods = false)
@ComponentScan(basePackageClasses = StatisticsModuleConfiguration.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.CUSTOM, classes = TypeExcludeFilter.class))
public class StatisticsModuleConfiguration {
}

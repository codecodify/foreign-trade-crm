package com.codecodify.crm.core.modules.order;

import com.codecodify.crm.core.modules.order.contract.infrastructure.persistence.OrderItemMapper;
import com.codecodify.crm.core.modules.order.contract.infrastructure.persistence.OrderMapper;
import org.apache.ibatis.annotations.Mapper;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.context.TypeExcludeFilter;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FilterType;

/**
 * Order 模块显式装配配置入口。
 * 组件扫描限于本模块根包并保留 {@link TypeExcludeFilter}，Mapper 扫描仅精确指向持久化包并过滤 {@link Mapper} 注解。
 */
@Configuration(proxyBeanMethods = false)
@ComponentScan(basePackageClasses = OrderModuleConfiguration.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.CUSTOM, classes = TypeExcludeFilter.class))
@MapperScan(basePackageClasses = {
        OrderMapper.class,
        OrderItemMapper.class
}, annotationClass = Mapper.class)
public class OrderModuleConfiguration {
}

package com.codecodify.crm.core.modules.product;

import com.codecodify.crm.core.modules.product.catalog.infrastructure.persistence.ProductMapper;
import com.codecodify.crm.core.modules.product.catalog.infrastructure.persistence.ProductPriceTierMapper;
import com.codecodify.crm.core.modules.product.category.infrastructure.persistence.ProductCategoryMapper;
import org.apache.ibatis.annotations.Mapper;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.context.TypeExcludeFilter;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FilterType;

/**
 * Product 模块显式装配配置入口。
 * 组件扫描锚定本模块根包并保留 {@link TypeExcludeFilter}，Mapper 扫描仅精确指向持久化包并过滤 {@link Mapper} 注解。
 */
@Configuration(proxyBeanMethods = false)
@ComponentScan(basePackageClasses = ProductModuleConfiguration.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.CUSTOM, classes = TypeExcludeFilter.class))
@MapperScan(basePackageClasses = {
        ProductCategoryMapper.class,
        ProductMapper.class,
        ProductPriceTierMapper.class
}, annotationClass = Mapper.class)
public class ProductModuleConfiguration {
}

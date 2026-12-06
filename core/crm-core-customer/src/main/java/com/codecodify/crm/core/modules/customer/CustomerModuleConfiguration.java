package com.codecodify.crm.core.modules.customer;

import com.codecodify.crm.core.modules.customer.dedup.infrastructure.persistence.CustomerBlacklistMapper;
import com.codecodify.crm.core.modules.customer.pool.infrastructure.persistence.CustomerClaimLogMapper;
import com.codecodify.crm.core.modules.customer.pool.infrastructure.persistence.CustomerOwnerRecordMapper;
import com.codecodify.crm.core.modules.customer.pool.infrastructure.persistence.CustomerPoolConfigMapper;
import com.codecodify.crm.core.modules.customer.profile.infrastructure.persistence.ContactMapper;
import com.codecodify.crm.core.modules.customer.profile.infrastructure.persistence.CustomerMapper;
import org.apache.ibatis.annotations.Mapper;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.context.TypeExcludeFilter;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FilterType;

/**
 * Customer 模块显式装配配置入口。
 * 组件扫描限于本模块根包并保留 {@link TypeExcludeFilter}，Mapper 扫描仅精确指向持久化包并过滤 {@link Mapper} 注解。
 */
@Configuration(proxyBeanMethods = false)
@ComponentScan(basePackageClasses = CustomerModuleConfiguration.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.CUSTOM, classes = TypeExcludeFilter.class))
@MapperScan(basePackageClasses = {
        CustomerMapper.class,
        ContactMapper.class,
        CustomerBlacklistMapper.class,
        CustomerPoolConfigMapper.class,
        CustomerOwnerRecordMapper.class,
        CustomerClaimLogMapper.class
}, annotationClass = Mapper.class)
public class CustomerModuleConfiguration {
}

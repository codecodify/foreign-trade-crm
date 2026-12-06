package com.codecodify.crm.core.modules.infra;

import com.codecodify.crm.core.modules.infra.file.infrastructure.persistence.BizAttachmentMapper;
import com.codecodify.crm.core.modules.infra.file.infrastructure.persistence.FileObjectMapper;
import org.apache.ibatis.annotations.Mapper;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.context.TypeExcludeFilter;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FilterType;

/**
 * Infra 模块显式装配配置入口。
 */
@Configuration(proxyBeanMethods = false)
@ComponentScan(basePackageClasses = InfraModuleConfiguration.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.CUSTOM, classes = TypeExcludeFilter.class))
@MapperScan(basePackageClasses = {
        FileObjectMapper.class,
        BizAttachmentMapper.class
}, annotationClass = Mapper.class)
public class InfraModuleConfiguration {
}

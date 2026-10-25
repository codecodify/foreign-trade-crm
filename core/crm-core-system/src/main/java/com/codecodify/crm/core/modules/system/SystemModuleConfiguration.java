package com.codecodify.crm.core.modules.system;

import com.codecodify.crm.core.modules.system.dept.infrastructure.persistence.DeptMapper;
import org.apache.ibatis.annotations.Mapper;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.context.TypeExcludeFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FilterType;

import java.time.Clock;

@Configuration(proxyBeanMethods = false)
@ComponentScan(basePackageClasses = SystemModuleConfiguration.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.CUSTOM, classes = TypeExcludeFilter.class))
// Mapper 扫描单独限定到持久化包，领域仓储及应用端口不属于 Mapper 候选。
@MapperScan(basePackageClasses = DeptMapper.class, annotationClass = Mapper.class)
public class SystemModuleConfiguration {

    @Bean
    public Clock systemClock() {
        return Clock.systemUTC();
    }
}

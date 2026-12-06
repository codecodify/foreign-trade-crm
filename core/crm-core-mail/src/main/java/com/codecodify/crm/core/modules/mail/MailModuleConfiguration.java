package com.codecodify.crm.core.modules.mail;

import com.codecodify.crm.core.modules.mail.mailbox.infrastructure.persistence.MailAccountMapper;
import com.codecodify.crm.core.modules.mail.mailbox.infrastructure.persistence.MailMessageMapper;
import org.apache.ibatis.annotations.Mapper;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.context.TypeExcludeFilter;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FilterType;

/**
 * Mail 模块显式装配配置入口。
 */
@Configuration(proxyBeanMethods = false)
@ComponentScan(basePackageClasses = MailModuleConfiguration.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.CUSTOM, classes = TypeExcludeFilter.class))
@MapperScan(basePackageClasses = {
        MailAccountMapper.class,
        MailMessageMapper.class
}, annotationClass = Mapper.class)
public class MailModuleConfiguration {
}

package com.codecodify.crm.core.modules.system;

import com.codecodify.crm.core.modules.system.auth.application.SecurityProperties;
import com.codecodify.crm.core.modules.system.auth.infrastructure.persistence.LoginLogMapper;
import com.codecodify.crm.core.modules.system.auth.infrastructure.persistence.UserTokenMapper;
import com.codecodify.crm.core.modules.system.dept.infrastructure.persistence.DeptMapper;
import com.codecodify.crm.core.modules.system.role.infrastructure.persistence.MenuMapper;
import com.codecodify.crm.core.modules.system.role.infrastructure.persistence.RoleMapper;
import com.codecodify.crm.core.modules.system.role.infrastructure.persistence.UserRoleMapper;
import com.codecodify.crm.core.modules.system.user.application.WorkTimeProperties;
import com.codecodify.crm.core.modules.system.user.infrastructure.persistence.UserMapper;
import org.apache.ibatis.annotations.Mapper;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.context.TypeExcludeFilter;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FilterType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;

@Configuration(proxyBeanMethods = false)
@ComponentScan(basePackageClasses = SystemModuleConfiguration.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.CUSTOM, classes = TypeExcludeFilter.class))
// Mapper 扫描单独限定到各子域持久化包，领域仓储及应用端口不属于 Mapper 候选。
@MapperScan(basePackageClasses = {DeptMapper.class, UserMapper.class,
        UserTokenMapper.class, LoginLogMapper.class,
        RoleMapper.class, MenuMapper.class, UserRoleMapper.class},
        annotationClass = Mapper.class)
@EnableConfigurationProperties({WorkTimeProperties.class, SecurityProperties.class})
public class SystemModuleConfiguration {

    @Bean
    public Clock systemClock() {
        return Clock.systemUTC();
    }

    /** BCrypt 哈希器：保存与校验密码的唯一算法入口，不保存明文。 */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}

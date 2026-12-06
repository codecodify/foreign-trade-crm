package com.codecodify.crm.core.modules.system;

import com.codecodify.crm.core.modules.system.auth.application.SecurityProperties;
import com.codecodify.crm.core.modules.system.auth.infrastructure.persistence.LoginLogMapper;
import com.codecodify.crm.core.modules.system.auth.infrastructure.persistence.UserTokenMapper;
import com.codecodify.crm.core.modules.system.company.infrastructure.persistence.CompanyBankAccountMapper;
import com.codecodify.crm.core.modules.system.company.infrastructure.persistence.CompanyProfileMapper;
import com.codecodify.crm.core.modules.system.currency.infrastructure.persistence.CurrencyConfigMapper;
import com.codecodify.crm.core.modules.system.currency.infrastructure.persistence.CurrencyRateMapper;
import com.codecodify.crm.core.modules.system.datapermission.infrastructure.persistence.BizMemberMapper;
import com.codecodify.crm.core.modules.system.dept.infrastructure.persistence.DeptMapper;
import com.codecodify.crm.core.modules.system.role.infrastructure.persistence.MenuMapper;
import com.codecodify.crm.core.modules.system.role.infrastructure.persistence.RoleDeptMapper;
import com.codecodify.crm.core.modules.system.role.infrastructure.persistence.RoleMapper;
import com.codecodify.crm.core.modules.system.role.infrastructure.persistence.RoleMenuMapper;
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
// 仅扫描各子域 persistence 包下的 MyBatis Mapper，排除领域仓储和应用端口接口。
@MapperScan(basePackageClasses = {DeptMapper.class, UserMapper.class,
        UserTokenMapper.class, LoginLogMapper.class,
        RoleMapper.class, MenuMapper.class, UserRoleMapper.class, RoleMenuMapper.class, RoleDeptMapper.class,
        BizMemberMapper.class, CurrencyConfigMapper.class, CurrencyRateMapper.class,
        CompanyProfileMapper.class, CompanyBankAccountMapper.class},
        annotationClass = Mapper.class)
@EnableConfigurationProperties({WorkTimeProperties.class, SecurityProperties.class})
public class SystemModuleConfiguration {

    @Bean
    public Clock systemClock() {
        return Clock.systemUTC();
    }

    /** 全局统一的 BCrypt 密码加密器。 */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}

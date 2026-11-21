package com.codecodify.crm.core.composition.support.persistence;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Lazy;

@Configuration(proxyBeanMethods = false)
@Import(DeptDataPermissionHandler.class)
public class MybatisPlusConfiguration {

    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor(@Lazy DeptDataPermissionHandler dataPermissionHandler) {
        var interceptor = new MybatisPlusInterceptor();
        // 数据权限拦截器必须置于分页拦截器之前，确保 count 与列表查询均受行级权限约束
        interceptor.addInnerInterceptor(new CrmDataPermissionInterceptor(dataPermissionHandler));
        interceptor.addInnerInterceptor(new PaginationInnerInterceptor(DbType.MYSQL));
        return interceptor;
    }
}

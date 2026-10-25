package com.codecodify.crm.core.server;

import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.codecodify.crm.core.composition.CrmCoreConfiguration;
import com.codecodify.crm.core.modules.system.SystemModuleConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;

import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(classes = CoreApplication.class, webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = "spring.autoconfigure.exclude=org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration")
class ModuleAssemblyTest {

    @Autowired
    private ApplicationContext context;

    @Test
    void applicationExplicitlyAssemblesCoreWithoutScanningUnselectedPackages() {
        assertThat(context.getBeansOfType(CrmCoreConfiguration.class)).hasSize(1);
        assertThat(context.getBeansOfType(SystemModuleConfiguration.class)).hasSize(1);
        assertThat(context.getBeansOfType(DataSource.class)).isEmpty();
        assertThat(context.containsBean("unselectedMarker")).isFalse();
        assertThat(context.getBeansOfType(MybatisPlusInterceptor.class)).hasSize(1);
        assertThat(context.getBean(MybatisPlusInterceptor.class).getInterceptors())
                .singleElement().isInstanceOf(PaginationInnerInterceptor.class);
    }

    @Test
    void topLevelTestConfigurationsAreExcludedUnlessExplicitlyImported() {
        assertThat(context.containsBean("systemTestOnlyMarker")).isFalse();
        assertThat(context.containsBean("serverTestOnlyMarker")).isFalse();
    }
}

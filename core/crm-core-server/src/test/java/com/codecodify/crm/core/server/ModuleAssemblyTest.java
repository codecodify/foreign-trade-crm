package com.codecodify.crm.core.server;

import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.codecodify.crm.core.composition.CrmCoreConfiguration;
import com.codecodify.crm.core.modules.system.SystemModuleConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;

class ModuleAssemblyTest {

    @Test
    void applicationExplicitlyAssemblesCoreWithoutScanningUnselectedPackages() {
        new ApplicationContextRunner()
                .withUserConfiguration(CoreApplication.class)
                .withPropertyValues("spring.autoconfigure.exclude="
                        + "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration")
                .run(context -> {
                    assertThat(context).hasNotFailed()
                            .hasSingleBean(CrmCoreConfiguration.class)
                            .hasSingleBean(SystemModuleConfiguration.class)
                            .hasSingleBean(MybatisPlusInterceptor.class)
                            .doesNotHaveBean(DataSource.class)
                            .doesNotHaveBean("unselectedMarker");
                    assertThat(context.getBean(MybatisPlusInterceptor.class).getInterceptors())
                            .singleElement().isInstanceOf(PaginationInnerInterceptor.class);
                });
    }
}

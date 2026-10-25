package com.codecodify.crm.core.server;

import com.codecodify.crm.core.modules.system.SystemTestConfiguration;
import com.codecodify.crm.core.composition.unselected.UnselectedCompositionConfiguration;
import com.codecodify.crm.core.modules.unselected.UnselectedModuleConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(classes = CoreApplication.class, webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {
                "spring.datasource.url=jdbc:mysql://127.0.0.1:1/explicit_check?connectTimeout=250&socketTimeout=250",
                "spring.datasource.username=explicit-check",
                "spring.datasource.password=explicit-check",
                "spring.flyway.enabled=false"})
@Import({SystemTestConfiguration.class, ServerTestConfiguration.class,
        UnselectedModuleConfiguration.class, UnselectedCompositionConfiguration.class})
class ExplicitTestConfigurationTest {

    @Autowired
    private ApplicationContext context;

    @Test
    void explicitlyImportedTestConfigurationsRemainAvailable() {
        assertThat(context.getBean("systemTestOnlyMarker")).isEqualTo("system-test-only");
        assertThat(context.getBean("serverTestOnlyMarker")).isEqualTo("server-test-only");
        assertThat(context.getBean("unselectedModuleMarker")).isEqualTo("must-be-explicitly-imported");
        assertThat(context.getBean("unselectedCompositionMarker")).isEqualTo("must-be-explicitly-imported");
        assertThat(context.containsBean("unselectedMarker")).isFalse();
    }
}

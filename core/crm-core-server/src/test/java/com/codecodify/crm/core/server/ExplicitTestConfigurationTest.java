package com.codecodify.crm.core.server;

import com.codecodify.crm.core.modules.system.SystemTestConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(classes = CoreApplication.class, webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = "spring.autoconfigure.exclude=org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration")
@Import({SystemTestConfiguration.class, ServerTestConfiguration.class})
class ExplicitTestConfigurationTest {

    @Autowired
    private ApplicationContext context;

    @Test
    void explicitlyImportedTestConfigurationsRemainAvailable() {
        assertThat(context.getBean("systemTestOnlyMarker")).isEqualTo("system-test-only");
        assertThat(context.getBean("serverTestOnlyMarker")).isEqualTo("server-test-only");
        assertThat(context.containsBean("unselectedMarker")).isFalse();
    }
}

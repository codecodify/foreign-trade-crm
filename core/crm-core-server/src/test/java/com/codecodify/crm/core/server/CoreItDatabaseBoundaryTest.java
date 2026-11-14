package com.codecodify.crm.core.server;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.mock.env.MockEnvironment;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CoreItDatabaseBoundaryTest {

    @Test
    void missingOrDevelopmentDatabaseFailsBeforeContextRefresh() {
        for (String database : new String[]{"", "crm", "mysql", "crm_dept_it"}) {
            try (var context = new GenericApplicationContext()) {
                context.setEnvironment(new MockEnvironment().withProperty("crm.test.database", database));
                assertThatThrownBy(() -> new CoreItDatabaseBoundary().initialize(context))
                        .isInstanceOf(IllegalArgumentException.class);
            }
        }
    }

    @Test
    void datasourceUrlMustMatchTheDeclaredTestDatabase() {
        try (var context = new GenericApplicationContext()) {
            context.setEnvironment(new MockEnvironment().withProperty("crm.test.database", "crm_dept_it_unit")
                    .withProperty("spring.datasource.url", "jdbc:mysql://127.0.0.1:33062/crm"));
            assertThatThrownBy(() -> new CoreItDatabaseBoundary().initialize(context))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @ParameterizedTest
    @CsvSource({"crm,expected-server", "crm_role_it_unit,another-server"})
    void actualConnectionMismatchStopsDependentBeansBeforeTheyCanMigrate(String database, String serverId)
            throws Exception {
        var dataSource = mock(DataSource.class);
        var connection = mock(Connection.class);
        var statement = mock(Statement.class);
        var rows = mock(ResultSet.class);
        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.createStatement()).thenReturn(statement);
        when(statement.executeQuery("SELECT DATABASE(), @@server_uuid")).thenReturn(rows);
        when(rows.next()).thenReturn(true);
        when(rows.getString(1)).thenReturn(database);
        when(rows.getString(2)).thenReturn(serverId);
        var migrated = new AtomicBoolean();
        try (var context = new GenericApplicationContext()) {
            CoreItDatabaseBoundary.verifyBeforeMigration(context, "crm_role_it_unit", "expected-server");
            context.registerBean("dataSource", DataSource.class, () -> dataSource);
            context.registerBean("wouldMigrate", Object.class, () -> {
                migrated.set(true);
                return new Object();
            }, definition -> definition.setDependsOn("dataSource"));

            assertThatThrownBy(context::refresh).hasRootCauseInstanceOf(IllegalStateException.class);
            assertThat(migrated).isFalse();
        }
    }

    @Test
    void roleHttpBoundaryRejectsMismatchedAuthenticationUrlBeforeConnecting() {
        try (var context = new GenericApplicationContext()) {
            context.setEnvironment(new MockEnvironment().withProperty("crm.auth-it.database", "crm_auth_it_unit")
                    .withProperty("crm.auth-it.url", "jdbc:mysql://127.0.0.1:33062/crm"));

            assertThatThrownBy(() -> new RoleHttpItDatabaseBoundary().initialize(context))
                    .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("URL 必须指向指定测试库");
        }
    }

    @Test
    void flywayCannotUseADevelopmentSchema() {
        assertThatThrownBy(() -> CoreItDatabaseBoundary.verifySchema("crm", "crm_dept_it_unit"))
                .isInstanceOf(IllegalStateException.class);
    }
}

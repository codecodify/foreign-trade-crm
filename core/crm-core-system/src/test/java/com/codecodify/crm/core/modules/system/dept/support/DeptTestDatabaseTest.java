package com.codecodify.crm.core.modules.system.dept.support;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;
import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DeptTestDatabaseTest {

    private static final String DATABASE = "crm_dept_it_unit";
    private static final String URL = "jdbc:mysql://127.0.0.1:33062/" + DATABASE + "?connectionTimeZone=UTC";

    private MockEnvironment environment() {
        return new MockEnvironment().withProperty("crm.dept-it.database", DATABASE)
                .withProperty("spring.datasource.url", URL);
    }

    @Test
    void missingDatabaseFailsBeforeAnyConnection() {
        assertThatThrownBy(() -> DeptTestDatabase.create(new MockEnvironment()))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("显式指定");
    }

    @Test
    void reservedMalformedAndOverlongNamesFailBeforeAnyConnection() {
        for (String name : List.of("crm", "mysql", "information_schema", "crm_dept_it", "crm_dept_it_bad`name",
                "crm_dept_it_中文", "crm_dept_it_" + "a".repeat(53))) {
            assertThatThrownBy(() -> DeptTestDatabase.create(environment().withProperty("crm.dept-it.database", name)))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void wrongAndAmbiguousUrlsFailBeforeAnyConnection() {
        for (String url : List.of("jdbc:mysql://127.0.0.1:33062/crm", "jdbc:mysql://127.0.0.1/" + DATABASE + "/extra",
                "jdbc:mysql://user:pass@127.0.0.1/" + DATABASE, "jdbc:mysql://127.0.0.1/" + DATABASE + "#fragment",
                "jdbc:mysql://127.0.0.1/crm_dept_it_%75nit", "jdbc:mysql:loadbalance://127.0.0.1/" + DATABASE)) {
            assertThatThrownBy(() -> DeptTestDatabase.create(environment().withProperty("spring.datasource.url", url)))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void adminConnectionComesFromActualDatasourceEndpoint() {
        var settings = DeptTestDatabase.Settings.from(environment()
                .withProperty("crm.dept-it.server-url", "jdbc:mysql://127.0.0.1:1/"));
        assertThat(settings.adminUrl()).isEqualTo("jdbc:mysql://127.0.0.1:33062/?connectionTimeZone=UTC");
    }

    @Test
    void cleanupRejectsActualCatalogMismatchEvenIfMetadataClaimsTheExpectedCatalog() throws Exception {
        verifyRejectedCleanup("crm", "server-a");
    }

    @Test
    void cleanupRejectsAnotherServerWithTheSameCatalog() throws Exception {
        verifyRejectedCleanup(DATABASE, "server-b");
    }

    private void verifyRejectedCleanup(String catalog, String server) throws Exception {
        var dataSource = mock(DataSource.class);
        var connection = mock(Connection.class);
        var statement = mock(Statement.class);
        var rows = mock(ResultSet.class);
        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.getCatalog()).thenReturn(DATABASE);
        when(connection.createStatement()).thenReturn(statement);
        when(statement.executeQuery("SELECT DATABASE(), @@server_uuid")).thenReturn(rows);
        when(rows.next()).thenReturn(true);
        when(rows.getString(1)).thenReturn(catalog);
        when(rows.getString(2)).thenReturn(server);
        var owned = new DeptTestDatabase(DeptTestDatabase.Settings.from(environment()), "server-a");

        assertThatThrownBy(() -> owned.cleanup(dataSource)).isInstanceOf(IllegalStateException.class);

        verify(statement, never()).executeUpdate(anyString());
    }

    @Test
    void cleanupVerifiesAndDeletesUsingOneConnection() throws Exception {
        var dataSource = mock(DataSource.class);
        var connection = mock(Connection.class);
        var statement = mock(Statement.class);
        var rows = mock(ResultSet.class);
        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.createStatement()).thenReturn(statement);
        when(statement.executeQuery("SELECT DATABASE(), @@server_uuid")).thenReturn(rows);
        when(rows.next()).thenReturn(true);
        when(rows.getString(1)).thenReturn(DATABASE);
        when(rows.getString(2)).thenReturn("server-a");

        new DeptTestDatabase(DeptTestDatabase.Settings.from(environment()), "server-a").cleanup(dataSource);

        verify(dataSource).getConnection();
        verify(statement).executeUpdate("DELETE FROM sys_dept WHERE id <> 100");
    }

    @Test
    void flywayCannotSwitchToAnotherSchema() {
        var owned = new DeptTestDatabase(DeptTestDatabase.Settings.from(environment()), "server-a");
        assertThatCode(() -> owned.verifySchema(null)).doesNotThrowAnyException();
        assertThatCode(() -> owned.verifySchema(DATABASE)).doesNotThrowAnyException();
        assertThatThrownBy(() -> owned.verifySchema("crm")).isInstanceOf(IllegalStateException.class);
    }
}

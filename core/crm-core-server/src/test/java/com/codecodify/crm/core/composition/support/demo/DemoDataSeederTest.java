package com.codecodify.crm.core.composition.support.demo;

import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.core.io.ClassPathResource;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 可选演示示例数据初始化器单元测试。
 */
class DemoDataSeederTest {

    @Test
    void seedScriptSplitsCleanlyAndCoversCoreTables() throws Exception {
        String raw = new ClassPathResource("demo/demo-seed.sql").getContentAsString(StandardCharsets.UTF_8);
        List<String> statements = DemoDataSeeder.splitSqlStatements(raw);

        assertThat(statements).hasSize(10);
        assertThat(statements.getFirst()).startsWith("UPDATE sys_company_profile");
        assertThat(statements).anyMatch(s -> s.contains("INSERT INTO crm_customer"))
                .anyMatch(s -> s.contains("INSERT INTO crm_product"))
                .anyMatch(s -> s.contains("INSERT INTO crm_inquiry"));
    }

    @Test
    void skipsExecutionWhenExistingCustomerRowsPresent() throws Exception {
        DataSource dataSource = mock(DataSource.class);
        Connection conn = mock(Connection.class);
        Statement countStmt = mock(Statement.class);
        ResultSet rs = mock(ResultSet.class);

        when(dataSource.getConnection()).thenReturn(conn);
        when(conn.createStatement()).thenReturn(countStmt);
        when(countStmt.executeQuery("SELECT COUNT(*) FROM crm_customer WHERE deleted_millis = 0")).thenReturn(rs);
        when(rs.next()).thenReturn(true);
        when(rs.getLong(1)).thenReturn(3L);

        new DemoDataSeeder(dataSource).run(new DefaultApplicationArguments());

        verify(conn, never()).setAutoCommit(false);
        verify(countStmt, never()).execute(anyString());
    }

    @Test
    void executesAllSeedStatementsInsideTransactionWhenDatabaseIsEmpty() throws Exception {
        DataSource dataSource = mock(DataSource.class);
        Connection conn = mock(Connection.class);
        Statement stmt = mock(Statement.class);
        PreparedStatement deptPs = mock(PreparedStatement.class);
        ResultSet emptyRs = mock(ResultSet.class);
        ResultSet adminRs = mock(ResultSet.class);
        ResultSet deptRs = mock(ResultSet.class);

        when(dataSource.getConnection()).thenReturn(conn);
        when(conn.getAutoCommit()).thenReturn(true);
        when(conn.createStatement()).thenReturn(stmt);
        when(stmt.executeQuery(contains("crm_customer"))).thenReturn(emptyRs);
        when(stmt.executeQuery(contains("crm_product"))).thenReturn(emptyRs);
        when(emptyRs.next()).thenReturn(true);
        when(emptyRs.getLong(1)).thenReturn(0L);
        when(stmt.executeQuery(contains("username = 'admin'"))).thenReturn(adminRs);
        when(adminRs.next()).thenReturn(true);
        when(adminRs.getLong(1)).thenReturn(888L);
        when(conn.prepareStatement(contains("SELECT dept_id FROM sys_user"))).thenReturn(deptPs);
        when(deptPs.executeQuery()).thenReturn(deptRs);
        when(deptRs.next()).thenReturn(true);
        when(deptRs.wasNull()).thenReturn(true);

        new DemoDataSeeder(dataSource).run(new DefaultApplicationArguments());

        InOrder order = inOrder(conn, stmt);
        order.verify(conn).setAutoCommit(false);
        order.verify(stmt, times(10)).execute(contains("888"));
        order.verify(conn).commit();
        order.verify(conn).setAutoCommit(true);
    }
}

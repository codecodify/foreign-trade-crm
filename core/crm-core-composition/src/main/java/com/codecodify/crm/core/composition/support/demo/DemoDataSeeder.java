package com.codecodify.crm.core.composition.support.demo;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;

import javax.sql.DataSource;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * 可选演示示例数据初始化器：仅当 {@code crm.demo.seed.enabled=true} 且系统处于空库状态
 * （{@code crm_customer} 与 {@code crm_product} 均无活跃记录）时，在单事务内幂等注入演示数据。
 */
@Order(Ordered.LOWEST_PRECEDENCE)
public class DemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);
    private static final String SEED_RESOURCE = "demo/demo-seed.sql";
    private static final long DEFAULT_USER_ID = 1L;
    private static final long DEFAULT_DEPT_ID = 100L;

    private final DataSource dataSource;

    public DemoDataSeeder(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public void run(ApplicationArguments args) {
        String rawSql = loadSeedSql();
        try (Connection conn = dataSource.getConnection()) {
            if (countActiveRows(conn, "crm_customer") > 0L || countActiveRows(conn, "crm_product") > 0L) {
                log.info("检测到现有客户或产品数据，跳过演示示例数据注入");
                return;
            }
            long ownerUserId = resolveOwnerUserId(conn);
            long deptId = resolveOwnerDeptId(conn, ownerUserId);
            String renderedSql = rawSql
                    .replace("{{DEMO_OWNER_USER_ID}}", Long.toString(ownerUserId))
                    .replace("{{DEMO_DEPT_ID}}", Long.toString(deptId));
            List<String> statements = splitSqlStatements(renderedSql);
            executeTransactionally(conn, statements);
            log.info("示例演示数据初始化完成（共执行 {} 条 SQL，归属用户 ID={}）", statements.size(), ownerUserId);
        } catch (SQLException ex) {
            throw new IllegalStateException("演示示例数据初始化失败：" + ex.getMessage(), ex);
        }
    }

    static List<String> splitSqlStatements(String rawSql) {
        StringBuilder cleaned = new StringBuilder(rawSql.length());
        for (String line : rawSql.split("\\R")) {
            String trimmedLine = line.trim();
            if (!trimmedLine.startsWith("--")) {
                cleaned.append(line).append('\n');
            }
        }
        List<String> statements = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inSingleQuote = false;
        String script = cleaned.toString();
        for (int i = 0; i < script.length(); i++) {
            char ch = script.charAt(i);
            if (ch == '\'' && (i == 0 || script.charAt(i - 1) != '\\')) {
                inSingleQuote = !inSingleQuote;
                current.append(ch);
            } else if (ch == ';' && !inSingleQuote) {
                String stmt = current.toString().trim();
                if (!stmt.isEmpty()) {
                    statements.add(stmt);
                }
                current.setLength(0);
            } else {
                current.append(ch);
            }
        }
        String tail = current.toString().trim();
        if (!tail.isEmpty()) {
            statements.add(tail);
        }
        return statements;
    }

    private static String loadSeedSql() {
        ClassPathResource resource = new ClassPathResource(SEED_RESOURCE);
        try {
            return resource.getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new IllegalStateException("无法读取演示数据脚本 " + SEED_RESOURCE, ex);
        }
    }

    private static long countActiveRows(Connection conn, String tableName) throws SQLException {
        String sql = "SELECT COUNT(*) FROM " + tableName + " WHERE deleted_millis = 0";
        try (Statement stmt = conn.createStatement(); ResultSet rs = stmt.executeQuery(sql)) {
            return rs.next() ? rs.getLong(1) : 0L;
        }
    }

    private static long resolveOwnerUserId(Connection conn) throws SQLException {
        String adminSql = "SELECT id FROM sys_user WHERE username = 'admin' AND deleted_millis = 0 LIMIT 1";
        try (Statement stmt = conn.createStatement(); ResultSet rs = stmt.executeQuery(adminSql)) {
            if (rs.next()) {
                return rs.getLong(1);
            }
        }
        String anySql = "SELECT id FROM sys_user WHERE deleted_millis = 0 ORDER BY id ASC LIMIT 1";
        try (Statement stmt = conn.createStatement(); ResultSet rs = stmt.executeQuery(anySql)) {
            if (rs.next()) {
                return rs.getLong(1);
            }
        }
        return DEFAULT_USER_ID;
    }

    private static long resolveOwnerDeptId(Connection conn, long userId) throws SQLException {
        String sql = "SELECT dept_id FROM sys_user WHERE id = ? AND deleted_millis = 0";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    long deptId = rs.getLong(1);
                    if (!rs.wasNull() && deptId > 0L) {
                        return deptId;
                    }
                }
            }
        }
        return DEFAULT_DEPT_ID;
    }

    private static void executeTransactionally(Connection conn, List<String> statements) throws SQLException {
        boolean previousAutoCommit = conn.getAutoCommit();
        conn.setAutoCommit(false);
        try {
            try (Statement stmt = conn.createStatement()) {
                for (String sql : statements) {
                    stmt.execute(sql);
                }
            }
            conn.commit();
        } catch (SQLException ex) {
            conn.rollback();
            throw ex;
        } finally {
            conn.setAutoCommit(previousAutoCommit);
        }
    }
}

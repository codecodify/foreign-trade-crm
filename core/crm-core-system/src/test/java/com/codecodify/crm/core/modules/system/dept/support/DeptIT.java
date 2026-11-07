package com.codecodify.crm.core.modules.system.dept.support;

import com.codecodify.crm.testing.system.DeptItApplication;
import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.ErrorCode;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;
import com.codecodify.crm.core.modules.system.api.dept.DeptApi;
import com.codecodify.crm.core.modules.system.api.dept.DeptDto;
import com.codecodify.crm.core.modules.system.dept.application.dto.DeptView;
import com.codecodify.crm.core.modules.system.dept.application.dto.DeptTreeNode;
import com.codecodify.crm.core.modules.system.dept.application.port.DeptDeleteGuard;
import com.codecodify.crm.core.modules.system.dept.infrastructure.persistence.DeptMapper;
import com.codecodify.crm.core.modules.system.dept.application.DeptApplicationService;
import com.codecodify.crm.core.modules.system.dept.application.dto.DeptCreateCommand;
import com.codecodify.crm.core.modules.system.dept.application.dto.DeptListQuery;
import com.codecodify.crm.core.modules.system.dept.application.dto.DeptUpdateCommand;
import com.codecodify.crm.core.modules.system.dept.application.dto.FieldChange;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.net.URI;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;
import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doAnswer;

/**
 * 真实 MySQL 8.0 集成验证：迁移与种子、ancestors 段匹配、CRUD、更新三态、
 * 逻辑删除、UTC datetime(3) 往返与删除/新增子部门并发矩阵。
 * 可通过 JVM 的 user.timezone 分别验证 UTC 与 Asia/Shanghai，数据库连接始终采用 UTC。
 */
@SpringBootTest(classes = DeptItApplication.class, webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles("mysql-it")
@ContextConfiguration(initializers = DeptItDatabaseInitializer.class)
class DeptIT {

    @Autowired
    DeptApplicationService deptService;
    @Autowired
    DeptMapper deptMapper;
    @Autowired
    DeptApi deptApi;
    /**
     * 仅为事务回归提供引用保护反例；显式替换用户域守卫，不代表 05 角色引用保护已实现。
     */
    @MockitoBean(name = "userDeptDeleteGuard")
    DeptDeleteGuard referenceGuard;
    @Autowired
    JdbcTemplate jdbcTemplate;
    @Autowired
    PlatformTransactionManager transactionManager;
    @Value("${crm.dept-it.database}")
    String expectedDatabase;
    @Autowired
    DeptTestDatabase ownedDatabase;
    @Autowired
    DataSource dataSource;
    @Autowired
    Environment environment;

    TransactionTemplate transactionTemplate() {
        return new TransactionTemplate(transactionManager);
    }

    @BeforeEach
    void seedLeaderUser() {
        // 用户模块的负责人校验已注册：为既有用例提供固定启用负责人（id=42）。
        jdbcTemplate.update("""
                INSERT INTO sys_user (id, username, password, nickname, creator, updater)
                VALUES (42, 'dept-it-leader', '$2a$10$placeholderhashfordeptitonly0000000000000', '部门负责人', 0, 0)
                """);
    }

    @AfterEach
    void cleanup() throws Exception {
        ownedDatabase.cleanup(dataSource);
    }

    private long create(String name, long parentId) {
        return deptService.createDept(new DeptCreateCommand(name, parentId, null, null, null));
    }

    private void insertFixture(long id, long parentId, String ancestors, String name) {
        jdbcTemplate.update("""
                INSERT INTO sys_dept (id, parent_id, ancestors, name, creator, updater)
                VALUES (?, ?, ?, ?, 0, 0)
                """, id, parentId, ancestors, name);
    }

    private TransactionTemplate repeatableReadTransaction() {
        var transaction = transactionTemplate();
        transaction.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
        return transaction;
    }

    @Test
    void migrationCreatesTableSeedAuditWithoutForeignKeys() {
        assertThat(jdbcTemplate.queryForObject("SELECT DATABASE()", String.class)).isEqualTo(expectedDatabase);
        assertThat(jdbcTemplate.queryForObject("SELECT @@session.time_zone", String.class)).isEqualTo("+00:00");

        var root = jdbcTemplate.queryForMap(
                "SELECT parent_id, ancestors, name, creator, updater, deleted_millis FROM sys_dept WHERE id = 100");
        assertThat(root.get("parent_id")).isEqualTo(0L);
        assertThat(root.get("ancestors")).isEqualTo("0");
        assertThat(root.get("name")).isEqualTo("总公司");
        assertThat(root.get("creator")).isEqualTo(0L);
        assertThat(root.get("updater")).isEqualTo(0L);
        assertThat(root.get("deleted_millis")).isEqualTo(0L);

        var foreignKeys = jdbcTemplate.queryForList("""
                SELECT CONSTRAINT_NAME FROM information_schema.KEY_COLUMN_USAGE
                WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_dept'
                  AND REFERENCED_TABLE_NAME IS NOT NULL
                """);
        assertThat(foreignKeys).isEmpty();
    }

    @Test
    void existingDatabaseIsRejectedWithoutChangingItsData() {
        long sentinel = create("已有库哨兵", 100L);

        assertThatThrownBy(() -> DeptTestDatabase.create(environment))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("此前不存在");

        assertThat(deptService.getDept(sentinel)).isPresent();
    }

    @Test
    void initializerRejectsUrlMismatchBeforeCreatingAnySchema() {
        long sentinel = create("URL 哨兵", 100L);
        String uncreated = "crm_dept_it_rejected_" + UUID.randomUUID().toString().replace("-", "");
        try (var context = new GenericApplicationContext()) {
            context.setEnvironment(new MockEnvironment().withProperty("crm.dept-it.database", uncreated)
                    .withProperty("spring.datasource.url", environment.getRequiredProperty("spring.datasource.url")));

            assertThatThrownBy(() -> new DeptItDatabaseInitializer().initialize(context))
                    .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("URL");
        }
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.SCHEMATA WHERE SCHEMA_NAME=?", Long.class, uncreated)).isZero();
        assertThat(deptService.getDept(sentinel)).isPresent();
    }

    @Test
    void cleanupRejectsAnotherActualCatalogAndPreservesItsSentinel() throws Exception {
        String sentinelDatabase = "crm_dept_it_sentinel_" + UUID.randomUUID().toString().replace("-", "");
        jdbcTemplate.execute("CREATE DATABASE `" + sentinelDatabase + "`");
        try {
            jdbcTemplate.execute("CREATE TABLE `" + sentinelDatabase + "`.sys_dept (id BIGINT PRIMARY KEY)");
            jdbcTemplate.update("INSERT INTO `" + sentinelDatabase + "`.sys_dept VALUES (777)");
            var settings = DeptTestDatabase.Settings.from(environment);
            URI uri = URI.create(settings.url().substring("jdbc:".length()));
            String otherUrl = "jdbc:mysql://" + uri.getRawAuthority() + "/" + sentinelDatabase
                    + (uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery());
            var otherDataSource = new DriverManagerDataSource(otherUrl, settings.username(), settings.password());

            assertThatThrownBy(() -> ownedDatabase.cleanup(otherDataSource))
                    .isInstanceOf(IllegalStateException.class).hasMessageContaining("非本次拥有");

            assertThat(jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM `" + sentinelDatabase + "`.sys_dept WHERE id=777", Long.class)).isEqualTo(1L);
        } finally {
            jdbcTemplate.execute("DROP DATABASE `" + sentinelDatabase + "`");
        }
    }

    @Test
    void batchExistenceProjectionIgnoresMissingAndDeletedRows() {
        long live = create("有效部门", 100L);
        long deleted = create("已删部门", 100L);
        deptService.deleteDept(deleted);

        assertThat(deptMapper.selectActiveIds(Set.of(live, deleted, 999L))).containsExactly(live);
        deptApi.validateDeptsExist(List.of(live, live));
        assertThatThrownBy(() -> deptApi.validateDeptsExist(List.of(live, deleted)))
                .isInstanceOfSatisfying(BusinessException.class,
                        error -> assertThat(error.getErrorCode()).isEqualTo(SystemErrorCodes.DEPT_NOT_FOUND));
    }

    @Test
    void disabledDepartmentsRemainExistingAndIncludedInOrganizationScope() {
        long disabled = deptService.createDept(new DeptCreateCommand("禁用部门", 100L, null, 0, 1));

        assertThat(deptApi.getDept(disabled)).hasValueSatisfying(dept -> {
            assertThat(dept.id()).isEqualTo(disabled);
            assertThat(dept.status()).isEqualTo(1);
        });
        assertThat(deptApi.getDepts(List.of(disabled))).extracting(DeptDto::id).containsExactly(disabled);
        deptApi.validateDeptsExist(List.of(disabled));
        assertThat(deptApi.getChildDeptIds(disabled)).containsExactly(disabled);
        assertThat(deptApi.getChildDeptIds(100L)).contains(disabled);
    }

    @Test
    void descendantQueryUsesFullSegmentMatch() {
        insertFixture(103L, 100L, "0,100", "销售部");
        insertFixture(130L, 100L, "0,100", "财务部");
        insertFixture(105L, 103L, "0,100,103", "销售一部");
        insertFixture(106L, 105L, "0,100,103,105", "一组");
        insertFixture(1030L, 100L, "0,100", "兄弟部门");
        // 1030 必须出现在祖链内，才能识别把 103 误当作其前缀的错误实现。
        insertFixture(107L, 1030L, "0,100,1030", "兄弟部门下级");

        assertThat(deptMapper.selectDescendantIds(103L)).containsExactlyInAnyOrder(105L, 106L);
        assertThat(deptService.getChildDeptIds(103L)).isEqualTo(Set.of(103L, 105L, 106L));
        assertThat(deptService.getChildDeptIds(130L)).isEqualTo(Set.of(130L));
        assertThat(deptService.getChildDeptIds(105L)).isEqualTo(Set.of(105L, 106L));
        assertThat(deptService.getChildDeptIds(1030L)).isEqualTo(Set.of(1030L, 107L));
        assertThat(deptService.getChildDeptIds(999L)).isEmpty();

        var explain = jdbcTemplate.queryForList("""
                EXPLAIN SELECT id FROM sys_dept
                WHERE deleted_millis = 0
                  AND LOCATE(CONCAT(',', 103, ','), CONCAT(',', ancestors, ',')) > 0
                """);
        assertThat(explain).isNotEmpty();
    }

    @Test
    void deletedMiddleNodeIsExcludedFromDescendantsWithoutAffectingActiveOnes() {
        long id103 = create("销售部", 100L);
        long id105 = create("销售一部", id103);
        long id106 = create("一组", id105);

        jdbcTemplate.update("UPDATE sys_dept SET deleted_millis = 999 WHERE id = ?", id105);

        assertThat(deptMapper.selectDescendantIds(id103)).containsExactly(id106);
        assertThat(deptService.getChildDeptIds(id103)).isEqualTo(Set.of(id103, id106));
    }

    @Test
    void createReadListAndPublicApi() {
        long id103 = create("销售部", 100L);
        long id130 = create("财务部", 100L);
        long id105 = deptService.createDept(new DeptCreateCommand("销售一部", id103, 42L, 2, 1));

        var dept103 = deptService.getDept(id103).orElseThrow();
        assertThat(deptMapper.selectById(id103).getAncestors()).isEqualTo("0,100");
        assertThat(dept103.sort()).isZero();
        assertThat(dept103.status()).isZero();
        assertThat(deptMapper.selectById(id103).getCreator()).isZero();

        var sales = deptService.getDeptList(new DeptListQuery("销售", null));
        assertThat(sales).extracting(DeptView::name).containsExactly("销售部", "销售一部");
        assertThat(sales).extracting(DeptView::sort).containsExactly(0, 2);

        var disabled = deptService.getDeptList(new DeptListQuery(null, 1));
        assertThat(disabled).extracting(DeptView::name).containsExactly("销售一部");

        var all = deptService.getDeptList(new DeptListQuery(null, null));
        assertThat(all).extracting(DeptView::sort).isSorted();

        assertThat(deptApi.getDept(id103)).map(DeptDto::name).contains("销售部");
        assertThat(deptApi.getDept(id105))
                .contains(new DeptDto(id105, id103, "销售一部", 42L, 1));
        assertThat(deptApi.getDepts(List.of(id103, id130))).hasSize(2);
        assertThat(deptApi.getDepts(List.of(id103, 999L))).hasSize(1);
        assertThat(deptApi.getDepts(List.of(id103, id105, 999L))).containsExactlyInAnyOrder(
                new DeptDto(id103, 100L, "销售部", null, 0),
                new DeptDto(id105, id103, "销售一部", 42L, 1));
        assertThat(deptApi.getDeptLeaderId(id105)).contains(42L);
        assertThat(deptApi.getDeptLeaderId(id130)).isEmpty();
        assertThat(deptApi.getChildDeptIds(id103)).isEqualTo(Set.of(id103, id105));
        deptApi.validateDeptsExist(List.of(id103, id130));
        var emptyBatch = deptApi.getDepts(null);
        assertThat(emptyBatch).isEmpty();
        assertThat(deptApi.getDepts(List.of())).isEmpty();
        assertThatThrownBy(() -> emptyBatch.add(new DeptDto(999L, 100L, "不应加入", null, 0)))
                .isInstanceOf(UnsupportedOperationException.class);
        deptApi.validateDeptsExist(null);
        deptApi.validateDeptsExist(List.of());
        var scope = deptApi.getChildDeptIds(id103);
        assertThatThrownBy(scope::clear).isInstanceOf(UnsupportedOperationException.class);
        assertThat(deptApi.getChildDeptIds(999L)).isEmpty();
        assertThatThrownBy(() -> deptApi.validateDeptsExist(List.of(id103, 999L)))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.DEPT_NOT_FOUND));
    }

    @Test
    void updateAppliesThreeStatesAndKeepsUnsuppliedFields() {
        long id = deptService.createDept(new DeptCreateCommand("销售一部", 100L, 42L, 1, 0));

        deptService.updateDept(new DeptUpdateCommand(id,
                FieldChange.of("销售二部"),
                FieldChange.absent(),
                FieldChange.of(null),
                FieldChange.of(5),
                FieldChange.of(1)));

        var updated = deptService.getDept(id).orElseThrow();
        assertThat(updated.name()).isEqualTo("销售二部");
        assertThat(updated.leaderUserId()).isNull();
        assertThat(updated.sort()).isEqualTo(5);
        assertThat(updated.status()).isEqualTo(1);
        assertThat(updated.parentId()).isEqualTo(100L);

        deptService.updateDept(new DeptUpdateCommand(id,
                FieldChange.absent(), FieldChange.absent(), FieldChange.absent(),
                FieldChange.absent(), FieldChange.absent()));
        var untouched = deptService.getDept(id).orElseThrow();
        assertThat(untouched.name()).isEqualTo("销售二部");
        assertThat(deptMapper.selectById(id).getUpdater()).isZero();

        assertThatThrownBy(() -> deptService.updateDept(new DeptUpdateCommand(id,
                FieldChange.absent(), FieldChange.of(999L), FieldChange.absent(),
                FieldChange.absent(), FieldChange.absent())))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.DEPT_MOVE_NOT_SUPPORTED));

        deptService.updateDept(new DeptUpdateCommand(id,
                FieldChange.absent(), FieldChange.of(100L), FieldChange.absent(),
                FieldChange.absent(), FieldChange.absent()));
        assertThat(deptService.getDept(id).orElseThrow().parentId()).isEqualTo(100L);
    }

    @Test
    void invalidUpdateCommandsLeaveTheExistingRowUnchanged() {
        long id = deptService.createDept(new DeptCreateCommand("命令边界", 100L, 42L, 5, 1));
        var before = jdbcTemplate.queryForMap("SELECT * FROM sys_dept WHERE id = ?", id);

        assertThatThrownBy(() -> deptService.updateDept(new DeptUpdateCommand(id,
                FieldChange.absent(), FieldChange.of(null), FieldChange.absent(),
                FieldChange.absent(), FieldChange.absent())))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("parentId");
        assertThatThrownBy(() -> deptService.updateDept(new DeptUpdateCommand(id,
                FieldChange.absent(), FieldChange.absent(), FieldChange.absent(),
                FieldChange.of(null), FieldChange.absent())))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("sort");
        assertThatThrownBy(() -> deptService.updateDept(new DeptUpdateCommand(id,
                FieldChange.of(null), FieldChange.absent(), FieldChange.absent(),
                FieldChange.absent(), FieldChange.absent())))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("name");
        assertThatThrownBy(() -> deptService.updateDept(new DeptUpdateCommand(id,
                FieldChange.absent(), FieldChange.absent(), FieldChange.absent(),
                FieldChange.absent(), FieldChange.of(null))))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("status");
        assertThatThrownBy(() -> deptService.updateDept(new DeptUpdateCommand(id,
                FieldChange.absent(), FieldChange.absent(), null,
                FieldChange.absent(), FieldChange.absent())))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("leaderUserId");

        assertThat(jdbcTemplate.queryForMap("SELECT * FROM sys_dept WHERE id = ?", id)).isEqualTo(before);
    }

    @Test
    void leaderOnlyUpdateKeepsOtherBusinessAndCreationAuditFields() {
        long id = deptService.createDept(new DeptCreateCommand("仅清空负责人", 100L, 42L, 5, 1));
        var before = jdbcTemplate.queryForMap("SELECT * FROM sys_dept WHERE id = ?", id);
        deptService.updateDept(new DeptUpdateCommand(id, FieldChange.absent(), FieldChange.absent(),
                FieldChange.of(null), FieldChange.absent(), FieldChange.absent()));
        var after = jdbcTemplate.queryForMap("SELECT * FROM sys_dept WHERE id = ?", id);
        assertThat(after.get("leader_user_id")).isNull();
        for (String column : List.of("id", "parent_id", "ancestors", "name", "sort", "status",
                "creator", "create_time", "deleted_millis")) {
            assertThat(after.get(column)).as(column).isEqualTo(before.get(column));
        }
        assertThat(after.get("updater")).isEqualTo(0L);
    }

    @Test
    void queryViewsAndTreePreserveDisabledFactsAndExcludeDeletedRows() {
        long enabled = create("查询快照", 100L);
        long disabled = deptService.createDept(new DeptCreateCommand("禁用视图", 100L, null, 1, 1));
        long deleted = create("删除视图", 100L);
        deptService.deleteDept(deleted);
        var snapshot = deptService.getDept(enabled).orElseThrow();
        var list = deptService.getDeptList(null);
        assertThat(list).extracting(DeptView::id).contains(enabled, disabled).doesNotContain(deleted);
        assertThatThrownBy(list::clear).isInstanceOf(UnsupportedOperationException.class);
        assertThat(treeIds(deptService.getDeptTree())).contains(100L, enabled, disabled).doesNotContain(deleted);
        deptService.updateDept(new DeptUpdateCommand(enabled, FieldChange.of("新的名称"), FieldChange.absent(),
                FieldChange.absent(), FieldChange.absent(), FieldChange.absent()));
        assertThat(snapshot.name()).isEqualTo("查询快照");
        assertThat(deptApi.getDept(disabled)).hasValueSatisfying(dept -> assertThat(dept.status()).isEqualTo(1));
    }

    @Test
    void guardFailureRollsBackItsSideEffectsAndPreservesTheDepartment() {
        long id = create("引用守卫回滚", 100L);
        var before = jdbcTemplate.queryForMap("SELECT * FROM sys_dept WHERE id = ?", id);
        var rejection = new BusinessException(new ErrorCode() {
            @Override public int code() { return 1999999001; }
            @Override public String message() { return "测试引用拒绝删除"; }
        });
        doAnswer(invocation -> {
            jdbcTemplate.update("UPDATE sys_dept SET name = '不应提交' WHERE id = ?", id);
            throw rejection;
        }).when(referenceGuard).checkDeletable(id);
        assertThatThrownBy(() -> deptService.deleteDept(id)).isSameAs(rejection);
        assertThat(jdbcTemplate.queryForMap("SELECT * FROM sys_dept WHERE id = ?", id)).isEqualTo(before);
    }

    @Test
    void outerTransactionRollbackRevertsARepositoryUpdate() {
        long id = deptService.createDept(new DeptCreateCommand("更新事务回滚", 100L, 42L, 5, 1));
        var before = jdbcTemplate.queryForMap("SELECT * FROM sys_dept WHERE id = ?", id);
        assertThatThrownBy(() -> transactionTemplate().executeWithoutResult(status -> {
            deptService.updateDept(new DeptUpdateCommand(id, FieldChange.of("不应提交"), FieldChange.absent(),
                    FieldChange.of(null), FieldChange.of(9), FieldChange.of(0)));
            throw new IllegalStateException("rollback");
        })).isInstanceOf(IllegalStateException.class);
        assertThat(jdbcTemplate.queryForMap("SELECT * FROM sys_dept WHERE id = ?", id)).isEqualTo(before);
    }

    private static Set<Long> treeIds(List<DeptTreeNode> nodes) {
        var ids = new LinkedHashSet<Long>();
        for (DeptTreeNode node : nodes) {
            ids.add(node.id());
            ids.addAll(treeIds(node.children()));
        }
        return Set.copyOf(ids);
    }

    @Test
    void deleteRulesAndLogicalDeletion() {
        assertThatThrownBy(() -> deptService.deleteDept(100L))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.DEPT_ROOT_DELETE_FORBIDDEN));

        long id103 = create("销售部", 100L);
        long id105 = create("销售一部", id103);

        assertThatThrownBy(() -> deptService.deleteDept(id103))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.DEPT_HAS_CHILDREN));

        deptService.deleteDept(id105);
        assertThat(deptService.getDept(id105)).isEmpty();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT deleted_millis FROM sys_dept WHERE id = ?", Long.class, id105)).isPositive();
        assertThat(deptMapper.selectDescendantIds(id103)).isEmpty();

        assertThatThrownBy(() -> deptService.deleteDept(id105))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.DEPT_NOT_FOUND));

        assertThatThrownBy(() -> create("孤儿", 0L))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.DEPT_PARENT_NOT_FOUND));
        assertThatThrownBy(() -> create("孤儿", 999L))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.DEPT_PARENT_NOT_FOUND));
    }

    @Test
    void utcDatetimeRoundTripAcrossJvmTimezone() {
        jdbcTemplate.update("UPDATE sys_dept SET create_time = '2026-01-02 03:04:05.678' WHERE id = 100");
        assertThat(deptMapper.selectById(100L).getCreateTime())
                .isEqualTo(Instant.parse("2026-01-02T03:04:05.678Z"));

        long id = create("时区验证部", 100L);
        Instant written = deptService.getDept(id).orElseThrow().createTime();
        String stored = jdbcTemplate.queryForObject(
                "SELECT DATE_FORMAT(create_time, '%Y-%m-%d %H:%i:%s.%f') FROM sys_dept WHERE id = ?",
                String.class, id);
        assertThat(stored).isEqualTo(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS")
                .withZone(ZoneOffset.UTC).format(written) + "000");
    }

    @Test
    void transactionRollbackLeavesNoRow() {
        var createdId = new AtomicReference<Long>();
        assertThatThrownBy(() -> transactionTemplate().execute(status -> {
            createdId.set(create("回滚部", 100L));
            throw new IllegalStateException("boom");
        })).isInstanceOf(IllegalStateException.class);

        assertThat(deptService.getDept(createdId.get())).isEmpty();
    }

    @Test
    void deleteDetectsCommittedChildEvenWhenOuterTransactionHasAnOlderReadView() {
        long parentId = create("旧快照父部门", 100L);
        var childId = new AtomicReference<Long>();
        try (var executor = Executors.newSingleThreadExecutor()) {
            assertThatThrownBy(() -> repeatableReadTransaction().executeWithoutResult(status -> {
                assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM sys_dept WHERE parent_id = ? AND deleted_millis = 0",
                        Long.class, parentId)).isZero();
                childId.set(await(executor.submit(() -> create("已提交子部门", parentId))));
                deptService.deleteDept(parentId);
            })).isInstanceOfSatisfying(BusinessException.class,
                    ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.DEPT_HAS_CHILDREN));
        }

        assertThat(deptService.getDept(parentId)).isPresent();
        assertThat(deptService.getDept(childId.get())).map(DeptView::parentId).contains(parentId);
        assertThat(jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM sys_dept child JOIN sys_dept parent ON child.parent_id = parent.id
                WHERE parent.id = ? AND parent.deleted_millis <> 0 AND child.deleted_millis = 0
                """, Long.class, parentId)).isZero();
    }

    @Test
    void updateRejectsTargetDeletedAfterOuterTransactionEstablishedItsReadView() {
        long id = create("并发删除目标", 100L);
        try (var executor = Executors.newSingleThreadExecutor()) {
            assertThatThrownBy(() -> repeatableReadTransaction().executeWithoutResult(status -> {
                assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM sys_dept WHERE id = ? AND deleted_millis = 0", Long.class, id))
                        .isEqualTo(1L);
                await(executor.submit(() -> deptService.deleteDept(id)));
                deptService.updateDept(new DeptUpdateCommand(id, FieldChange.of("不应更新"),
                        FieldChange.absent(), FieldChange.absent(), FieldChange.absent(), FieldChange.absent()));
            })).isInstanceOfSatisfying(BusinessException.class,
                    ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.DEPT_NOT_FOUND));
        }
        assertThat(deptService.getDept(id)).isEmpty();
        assertThat(jdbcTemplate.queryForObject("SELECT name FROM sys_dept WHERE id = ?", String.class, id))
                .isEqualTo("并发删除目标");
    }

    @Test
    void logicalDeletionRefreshesAuditAndKeepsCreationFields() {
        long id = create("删除审计部门", 100L);
        jdbcTemplate.update("""
                UPDATE sys_dept SET creator=7, create_time='2019-01-01 00:00:00.000',
                    updater=42, update_time='2020-01-01 00:00:00.000' WHERE id=?
                """, id);

        deptService.deleteDept(id);

        assertThat(deptService.getDept(id)).isEmpty();
        assertThat(jdbcTemplate.queryForObject("SELECT creator FROM sys_dept WHERE id=?", Long.class, id)).isEqualTo(7L);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT DATE_FORMAT(create_time, '%Y-%m-%d %H:%i:%s.%f') FROM sys_dept WHERE id=?", String.class, id))
                .isEqualTo("2019-01-01 00:00:00.000000");
        assertThat(jdbcTemplate.queryForObject("SELECT updater FROM sys_dept WHERE id=?", Long.class, id)).isZero();
        long deletedMillis = jdbcTemplate.queryForObject("SELECT deleted_millis FROM sys_dept WHERE id=?", Long.class, id);
        assertThat(deletedMillis).isPositive();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT CAST(UNIX_TIMESTAMP(update_time) * 1000 AS SIGNED) FROM sys_dept WHERE id=?", Long.class, id))
                .isEqualTo(deletedMillis);
    }

    @Test
    void concurrentDeleteParentVersusCreateChildNeverProducesOrphan() throws Exception {
        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            for (int i = 0; i < 10; i++) {
                final int round = i;
                long parentId = transactionTemplate().execute(status -> create("并发父-" + round, 100L));

                CountDownLatch start = new CountDownLatch(1);
                Future<Boolean> delete = executor.submit(() -> {
                    start.await();
                    return transactionTemplate().execute(status -> {
                        deptService.deleteDept(parentId);
                        return true;
                    });
                });
                Future<Long> create = executor.submit(() -> {
                    start.await();
                    return transactionTemplate().execute(status ->
                            create("并发子-" + round, parentId));
                });
                start.countDown();

                boolean deleted = completed(delete);
                boolean created = completed(create);

                assertThat(deleted && created)
                        .as("删除与并发新增子部门不能同时成功（第 %d 轮）", i)
                        .isFalse();
                assertThat(deleted || created).as("至少一个并发操作必须成功（第 %d 轮）", i).isTrue();

                boolean parentActive = jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM sys_dept WHERE id = ? AND deleted_millis = 0",
                        Integer.class, parentId) == 1;
                boolean hasActiveChild = jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM sys_dept WHERE parent_id = ? AND deleted_millis = 0",
                        Integer.class, parentId) > 0;
                if (!parentActive) {
                    assertThat(hasActiveChild)
                            .as("父部门已删除时不能存在有效子部门（第 %d 轮）", i)
                            .isFalse();
                }
            }
        }
    }

    private boolean completed(Future<?> future) {
        try {
            future.get(30, TimeUnit.SECONDS);
            return true;
        } catch (ExecutionException e) {
            if (e.getCause() instanceof BusinessException business
                    && Set.of(SystemErrorCodes.DEPT_HAS_CHILDREN, SystemErrorCodes.DEPT_PARENT_NOT_FOUND)
                    .contains(business.getErrorCode())) {
                return false;
            }
            throw new AssertionError("并发操作出现非预期异常", e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("并发用例被中断", e);
        } catch (TimeoutException e) {
            throw new IllegalStateException("并发用例超时，疑似锁等待挂起", e);
        }
    }

    private <T> T await(Future<T> future) {
        try {
            return future.get(10, TimeUnit.SECONDS);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("并发操作被中断", exception);
        } catch (ExecutionException | TimeoutException exception) {
            throw new IllegalStateException("并发操作未正常完成", exception);
        }
    }
}

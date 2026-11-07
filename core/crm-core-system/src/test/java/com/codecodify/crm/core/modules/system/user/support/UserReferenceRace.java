package com.codecodify.crm.core.modules.system.user.support;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;
import com.codecodify.crm.core.modules.system.dept.application.DeptApplicationService;
import com.codecodify.crm.core.modules.system.dept.application.dto.DeptCreateCommand;
import com.codecodify.crm.core.modules.system.dept.application.dto.DeptUpdateCommand;
import com.codecodify.crm.core.modules.system.dept.application.dto.FieldChange;
import com.codecodify.crm.core.modules.system.dept.infrastructure.persistence.DeptPersistenceAdapter;
import com.codecodify.crm.core.modules.system.user.application.UserApplicationService;
import com.codecodify.crm.core.modules.system.user.application.dto.UserCreateCommand;
import com.codecodify.crm.core.modules.system.user.infrastructure.persistence.UserPersistenceAdapter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.SQLException;
import java.time.Instant;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.doAnswer;

/** 在真实 SQL 之间暂停，稳定复现间隙锁与用户行锁竞争；不替换数据库操作。 */
final class UserReferenceRace {
    private final UserApplicationService users;
    private final DeptApplicationService depts;
    private final UserPersistenceAdapter userStore;
    private final DeptPersistenceAdapter deptStore;
    private final JdbcTemplate jdbc;
    private final PlatformTransactionManager manager;

    UserReferenceRace(UserApplicationService users, DeptApplicationService depts,
                      UserPersistenceAdapter userStore, DeptPersistenceAdapter deptStore,
                      JdbcTemplate jdbc, PlatformTransactionManager manager) {
        this.users = users;
        this.depts = depts;
        this.userStore = userStore;
        this.deptStore = deptStore;
        this.jdbc = jdbc;
        this.manager = manager;
    }

    void verify(String prefix, boolean createDepartment, boolean outerTransaction) throws Exception {
        long user = create(prefix + "-user");
        long dept = createDepartment ? 0 : depts.createDept(new DeptCreateCommand(prefix, 100L, null, null, 0));
        long assignmentSentinel = outerTransaction ? create(prefix + "-a") : 0;
        long deletionSentinel = outerTransaction ? create(prefix + "-d") : 0;
        var validated = new CountDownLatch(1);
        var checked = new CountDownLatch(1);
        var deadlocks = new AtomicInteger();
        var validations = new AtomicInteger();
        var referenceReads = new AtomicInteger();

        doAnswer(invocation -> {
            Object value = invocation.callRealMethod();
            validations.incrementAndGet();
            validated.countDown();
            await(checked);
            return value;
        }).when(userStore).getUserForUpdate(user);
        doAnswer(invocation -> {
            await(validated);
            Object result = invocation.callRealMethod();
            referenceReads.incrementAndGet();
            checked.countDown();
            return result;
        }).when(userStore).hasDeptLeaderReferenceForUpdate(user);
        doAnswer(invocation -> {
            try { return invocation.callRealMethod(); }
            catch (Throwable failure) { countDeadlock(failure, deadlocks); throw failure; }
        }).when(userStore).lockById(user);
        if (createDepartment) {
            doAnswer(invocation -> {
                try { return invocation.callRealMethod(); }
                catch (Throwable failure) { countDeadlock(failure, deadlocks); throw failure; }
            }).when(deptStore).create(argThat(value -> value != null && Long.valueOf(user).equals(value.leaderUserId())),
                    anyLong(), any(Instant.class));
        } else {
            doAnswer(invocation -> {
                try { return invocation.callRealMethod(); }
                catch (Throwable failure) { countDeadlock(failure, deadlocks); throw failure; }
            }).when(deptStore).update(argThat(value -> value != null && value.persistedId() == dept), anyLong(), any(Instant.class));
        }

        try (var executor = Executors.newFixedThreadPool(2)) {
            var assignment = executor.submit(() -> complete(() -> execute(outerTransaction, () -> {
                if (outerTransaction) { jdbc.update("UPDATE sys_user SET remark='assignment' WHERE id=?", assignmentSentinel); }
                if (createDepartment) {
                    depts.createDept(new DeptCreateCommand(prefix, 100L, user, null, 0));
                } else {
                    depts.updateDept(new DeptUpdateCommand(dept, FieldChange.absent(), FieldChange.absent(),
                            FieldChange.of(user), FieldChange.absent(), FieldChange.absent()));
                }
            })));
            var deletion = executor.submit(() -> complete(() -> execute(outerTransaction, () -> {
                if (outerTransaction) { jdbc.update("UPDATE sys_user SET remark='deletion' WHERE id=?", deletionSentinel); }
                users.deleteUser(user);
            })));
            var assigned = assignment.get(15, TimeUnit.SECONDS);
            var deleted = deletion.get(15, TimeUnit.SECONDS);
            assertThat(assigned.committed() ^ deleted.committed()).as("两个互斥写入必须恰有一方提交").isTrue();
            assertThat(deadlocks.get()).as("必须真正发生 1213，而不是普通顺序执行").isGreaterThanOrEqualTo(1);
            assertThat(jdbc.queryForObject("""
                    SELECT COUNT(*) FROM sys_dept d JOIN sys_user u ON u.id=d.leader_user_id
                    WHERE u.id=? AND d.deleted_millis=0 AND u.deleted_millis<>0
                    """, Long.class, user)).isZero();
            if (outerTransaction) {
                assertThat(assigned.committed() ? deleted.error() : assigned.error())
                        .isEqualTo(SystemErrorCodes.SYSTEM_CONCURRENT_MODIFICATION);
                assertThat(validations).hasValue(1);
                assertThat(referenceReads).hasValue(1);
                assertThat(jdbc.queryForObject("SELECT remark FROM sys_user WHERE id=?", String.class, assignmentSentinel))
                        .isEqualTo(assigned.committed() ? "assignment" : null);
                assertThat(jdbc.queryForObject("SELECT remark FROM sys_user WHERE id=?", String.class, deletionSentinel))
                        .isEqualTo(deleted.committed() ? "deletion" : null);
            } else {
                assertThat(assigned.committed() ? deleted.error() : assigned.error())
                        .isIn(SystemErrorCodes.USER_NOT_FOUND, SystemErrorCodes.USER_REFERENCED_AS_DEPT_LEADER);
                assertThat(validations.get() + referenceReads.get()).as("独立事务死锁后必须重跑完整用例").isGreaterThan(2);
            }
        }
    }

    private void execute(boolean outer, Runnable action) {
        if (outer) { new TransactionTemplate(manager).executeWithoutResult(status -> action.run()); }
        else { action.run(); }
    }

    private long create(String username) {
        return users.createUser(new UserCreateCommand(username, "secret1", "并发用户", null,
                null, null, null, null, null, null, null)).id();
    }

    private static Outcome complete(Runnable action) {
        try { action.run(); return new Outcome(true, null); }
        catch (BusinessException conflict) {
            assertThat(conflict.getErrorCode()).isIn(Set.of(SystemErrorCodes.SYSTEM_CONCURRENT_MODIFICATION,
                    SystemErrorCodes.USER_NOT_FOUND, SystemErrorCodes.USER_REFERENCED_AS_DEPT_LEADER));
            return new Outcome(false, (SystemErrorCodes) conflict.getErrorCode());
        }
    }

    private record Outcome(boolean committed, SystemErrorCodes error) {
    }

    private static void countDeadlock(Throwable failure, AtomicInteger count) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sql && sql.getErrorCode() == 1213) {
                count.incrementAndGet(); return;
            }
        }
    }

    private static void await(CountDownLatch latch) throws InterruptedException {
        assertThat(latch.await(10, TimeUnit.SECONDS)).as("并发暂停点必须及时到达").isTrue();
    }
}

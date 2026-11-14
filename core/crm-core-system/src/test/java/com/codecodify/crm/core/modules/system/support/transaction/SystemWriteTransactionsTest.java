package com.codecodify.crm.core.modules.system.support.transaction;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;
import org.junit.jupiter.api.Test;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.transaction.UnexpectedRollbackException;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.SmartTransactionObject;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 使用 Spring 的真实事务模板验证边界；数据库锁行为另由 UserIT 验证。 */
class SystemWriteTransactionsTest {
    private final RecordingManager manager = new RecordingManager();
    private final SystemWriteTransactions transactions = new SystemWriteTransactions(manager);

    @Test
    void retriesTheWholeCallbackOnlyAfterRollbackAndStartsAFreshTransaction() {
        var attempts = new AtomicInteger();
        String result = transactions.required(() -> {
            if (attempts.incrementAndGet() == 1) {
                throw deadlock();
            }
            return "committed";
        });
        assertThat(result).isEqualTo("committed");
        assertThat(manager.events).containsExactly("begin-1", "rollback-1", "begin-2", "commit-2");
        assertThat(attempts).hasValue(2);
    }

    @Test
    void exhaustedDeadlocksBecomeAControlledConflictAfterThreeRollbacks() {
        var attempts = new AtomicInteger();
        assertThatThrownBy(() -> transactions.required((Runnable) () -> {
            attempts.incrementAndGet();
            throw deadlock();
        })).hasCauseInstanceOf(CannotAcquireLockException.class).isInstanceOfSatisfying(BusinessException.class,
                ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.SYSTEM_CONCURRENT_MODIFICATION));
        assertThat(attempts).hasValue(3);
        assertThat(manager.events).containsExactly("begin-1", "rollback-1", "begin-2", "rollback-2", "begin-3", "rollback-3");
    }

    @Test
    void joiningAnOuterTransactionDoesNotRetryAndCannotCommitAfterTheConflictIsCaught() {
        manager.setGlobalRollbackOnParticipationFailure(false);
        var attempts = new AtomicInteger();
        assertThatThrownBy(() -> new TransactionTemplate(manager).executeWithoutResult(outer -> {
            try {
                transactions.required((Runnable) () -> {
                    attempts.incrementAndGet();
                    throw deadlock();
                });
            } catch (BusinessException conflict) {
                assertThat(conflict.getErrorCode()).isEqualTo(SystemErrorCodes.SYSTEM_CONCURRENT_MODIFICATION);
                assertThat(outer.isRollbackOnly()).isTrue();
            }
        })).isInstanceOf(UnexpectedRollbackException.class);
        assertThat(attempts).hasValue(1);
        assertThat(manager.events).containsExactly("begin-1", "rollback-1");
    }

    @Test
    void successfulParticipationUsesTheSameOuterTransaction() {
        new TransactionTemplate(manager).executeWithoutResult(outer -> {
            Object identity = manager.current.get();
            assertThat(transactions.required(() -> manager.current.get())).isSameAs(identity);
            assertThat(manager.events).containsExactly("begin-1");
        });
        assertThat(manager.events).containsExactly("begin-1", "commit-1");
    }

    @Test
    void businessErrorsLockTimeoutsAndConnectionFailuresAreNotRetried() {
        var business = new BusinessException(SystemErrorCodes.USER_NOT_FOUND);
        var timeout = new CannotAcquireLockException("timeout", new SQLException("timeout", "HY000", 1205));
        var connection = new SQLException("connection lost", "08006", 0);
        connection.initCause(new SQLException("earlier deadlock", "40001", 1213));
        for (var failure : List.of(business, timeout, new CannotAcquireLockException("connection", connection))) {
            int count = manager.sequence;
            assertThatThrownBy(() -> transactions.required((Runnable) () -> { throw failure; })).isSameAs(failure);
            assertThat(manager.sequence).isEqualTo(count + 1);
        }
    }

    @Test
    void anUnknownCommitResultIsNeverReplayed() {
        var attempts = new AtomicInteger();
        var unknown = new TransactionSystemException("commit outcome unknown", new SQLException("link lost", "08007", 0));
        manager.commitFailure = unknown;
        assertThatThrownBy(() -> transactions.required((Runnable) attempts::incrementAndGet)).isSameAs(unknown);
        assertThat(attempts).hasValue(1);
        assertThat(manager.sequence).isEqualTo(1);
    }

    @Test
    void aRollbackFailureIsNeverMistakenForAConfirmedRollback() {
        var attempts = new AtomicInteger();
        manager.rollbackFailure = new TransactionSystemException("rollback failed", new SQLException("link lost", "08006", 0));
        assertThatThrownBy(() -> transactions.required((Runnable) () -> {
            attempts.incrementAndGet();
            throw deadlock();
        })).isSameAs(manager.rollbackFailure);
        assertThat(attempts).hasValue(1);
    }

    private static RuntimeException deadlock() {
        return new CannotAcquireLockException("deadlock", new SQLException("deadlock", "40001", 1213));
    }

    private static final class State implements SmartTransactionObject {
        int id;
        boolean active;
        boolean rollbackOnly;
        @Override public boolean isRollbackOnly() { return rollbackOnly; }
    }

    private static final class RecordingManager extends AbstractPlatformTransactionManager {
        final ThreadLocal<State> current = new ThreadLocal<>();
        final List<String> events = new ArrayList<>();
        int sequence;
        RuntimeException commitFailure;
        RuntimeException rollbackFailure;

        @Override protected Object doGetTransaction() {
            return current.get() == null ? new State() : current.get();
        }
        @Override protected boolean isExistingTransaction(Object transaction) { return ((State) transaction).active; }
        @Override protected void doBegin(Object transaction, TransactionDefinition definition) {
            var state = (State) transaction;
            state.id = ++sequence;
            state.active = true;
            current.set(state);
            events.add("begin-" + state.id);
        }
        @Override protected void doCommit(DefaultTransactionStatus status) {
            events.add("commit-" + ((State) status.getTransaction()).id);
            if (commitFailure != null) { throw commitFailure; }
        }
        @Override protected void doRollback(DefaultTransactionStatus status) {
            events.add("rollback-" + ((State) status.getTransaction()).id);
            if (rollbackFailure != null) { throw rollbackFailure; }
        }
        @Override protected void doSetRollbackOnly(DefaultTransactionStatus status) {
            ((State) status.getTransaction()).rollbackOnly = true;
        }
        @Override protected void doCleanupAfterCompletion(Object transaction) { current.remove(); }
    }
}

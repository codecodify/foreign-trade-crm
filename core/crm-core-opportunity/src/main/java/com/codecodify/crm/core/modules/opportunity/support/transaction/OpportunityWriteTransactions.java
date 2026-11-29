package com.codecodify.crm.core.modules.opportunity.support.transaction;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.opportunity.OpportunityErrorCodes;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.SQLException;
import java.util.function.Supplier;

/**
 * Opportunity 写操作的 REQUIRED 事务边界。仅对 MySQL 明确已回滚的死锁（1213 / 40001）整事务重试最多 3 次。
 */
@Component
public final class OpportunityWriteTransactions {

    private static final int MAX_ATTEMPTS = 3;
    private final TransactionTemplate transactions;

    public OpportunityWriteTransactions(PlatformTransactionManager transactionManager) {
        this.transactions = new TransactionTemplate(transactionManager);
    }

    public void required(Runnable action) {
        required(() -> {
            action.run();
            return null;
        });
    }

    public <T> T required(Supplier<T> action) {
        boolean participating = TransactionSynchronizationManager.isActualTransactionActive();
        for (int attempt = 1; ; attempt++) {
            try {
                return transactions.execute(status -> {
                    try {
                        return action.get();
                    } catch (RuntimeException exception) {
                        if (isRolledBackDeadlock(exception)) {
                            status.setRollbackOnly();
                        }
                        throw exception;
                    }
                });
            } catch (RuntimeException exception) {
                if (!isRolledBackDeadlock(exception)) {
                    throw exception;
                }
                if (participating || attempt == MAX_ATTEMPTS) {
                    var conflict = new BusinessException(OpportunityErrorCodes.OPPORTUNITY_CONCURRENT_MODIFICATION);
                    conflict.initCause(exception);
                    throw conflict;
                }
            }
        }
    }

    private static boolean isRolledBackDeadlock(Throwable exception) {
        if (exception instanceof TransactionSystemException) {
            return false;
        }
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sql) {
                return sql.getErrorCode() == 1213 && "40001".equals(sql.getSQLState());
            }
        }
        return false;
    }
}

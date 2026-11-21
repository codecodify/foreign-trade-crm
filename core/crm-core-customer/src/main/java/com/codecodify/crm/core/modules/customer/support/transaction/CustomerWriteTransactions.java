package com.codecodify.crm.core.modules.customer.support.transaction;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.customer.CustomerErrorCodes;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.SQLException;
import java.util.function.Supplier;

/**
 * Customer 写操作的 REQUIRED 事务边界。仅重试 MySQL 明确已回滚的死锁（1213 / 40001）；
 * 已加入外层事务时不重放局部用例、不另开事务，保持外层整体回滚。
 */
@Component
public final class CustomerWriteTransactions {

    private static final int MAX_ATTEMPTS = 3;
    private final TransactionTemplate transactions;

    public CustomerWriteTransactions(PlatformTransactionManager transactionManager) {
        this.transactions = new TransactionTemplate(transactionManager);
    }

    /** 无返回值的写事务入口，死锁重试与外层回滚规则与带返回值版本一致。 */
    public void required(Runnable action) {
        required(() -> {
            action.run();
            return null;
        });
    }

    /** 独立用例最多执行三次完整事务；回调只含同库事务操作，不得包含外部副作用。 */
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
                    var conflict = new BusinessException(CustomerErrorCodes.CUSTOMER_CONCURRENT_MODIFICATION);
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

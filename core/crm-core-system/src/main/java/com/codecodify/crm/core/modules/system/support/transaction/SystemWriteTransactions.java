package com.codecodify.crm.core.modules.system.support.transaction;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.SQLException;
import java.util.function.Supplier;

/**
 * System 引用写入的 REQUIRED 事务边界。仅重试 MySQL 明确已回滚的死锁；
 * 已加入外层事务时不重放局部用例、不另开事务，保持外层整体回滚。
 */
@Component
public final class SystemWriteTransactions {

    private static final int MAX_ATTEMPTS = 3;
    private final TransactionTemplate transactions;

    public SystemWriteTransactions(PlatformTransactionManager transactionManager) {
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
                            // 即使外层关闭了异常传播，也不能继续提交已被 MySQL 回滚的外层事务。
                            status.setRollbackOnly();
                        }
                        throw exception;
                    }
                });
            } catch (RuntimeException exception) {
                if (!isRolledBackDeadlock(exception)) {
                    // 业务拒绝、锁等待超时、连接中断及提交结果不明均不重放。
                    throw exception;
                }
                if (participating || attempt == MAX_ATTEMPTS) {
                    var conflict = new BusinessException(SystemErrorCodes.SYSTEM_CONCURRENT_MODIFICATION);
                    conflict.initCause(exception);
                    throw conflict;
                }
                // execute 已完成本次回滚和资源清理，下一次重新取得整个事务。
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

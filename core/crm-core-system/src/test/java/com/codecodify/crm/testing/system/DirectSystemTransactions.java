package com.codecodify.crm.testing.system;

import com.codecodify.crm.core.modules.system.support.transaction.SystemWriteTransactions;

import java.util.function.Supplier;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;

/** 单元测试使用的直通事务工具（直接执行回调）；真实事务隔离由事务专项单测与 MySQL IT 验证。 */
public final class DirectSystemTransactions {
    private DirectSystemTransactions() {
    }

    @SuppressWarnings("unchecked")
    public static SystemWriteTransactions stub() {
        var transactions = mock(SystemWriteTransactions.class);
        lenient().when(transactions.required(any(Supplier.class))).thenAnswer(invocation ->
                invocation.getArgument(0, Supplier.class).get());
        lenient().doAnswer(invocation -> {
            invocation.getArgument(0, Runnable.class).run();
            return null;
        }).when(transactions).required(any(Runnable.class));
        return transactions;
    }
}

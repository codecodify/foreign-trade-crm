package com.codecodify.crm.testing.system;

import com.codecodify.crm.core.modules.system.support.transaction.SystemWriteTransactions;

import java.util.function.Supplier;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;

/** 纯应用编排单测的直通替身；真实事务边界由事务专项与 MySQL IT 验证。 */
public final class DirectSystemTransactions {
    private DirectSystemTransactions() {
    }

    public static SystemWriteTransactions stub() {
        var transactions = mock(SystemWriteTransactions.class);
        lenient().when(transactions.required(any())).thenAnswer(invocation ->
                ((Supplier<?>) invocation.getArgument(0)).get());
        return transactions;
    }
}

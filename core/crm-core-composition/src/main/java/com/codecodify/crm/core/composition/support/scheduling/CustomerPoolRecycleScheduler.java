package com.codecodify.crm.core.composition.support.scheduling;

import com.codecodify.crm.core.modules.customer.api.CustomerApi;
import com.codecodify.crm.core.modules.system.api.datapermission.DataPermissionApi;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;

import java.util.Set;

/**
 * 公海超期客户定时自动回收任务：每日在系统后台作用域内分批调用 {@link CustomerApi#recycleExpiredCustomers(int)}，
 * 避免长期未跟进或未成交的私海客户占用名额。
 */
public class CustomerPoolRecycleScheduler {

    private static final Logger log = LoggerFactory.getLogger(CustomerPoolRecycleScheduler.class);
    private static final int BATCH_SIZE = 100;
    private static final int MAX_BATCHES_PER_RUN = 20;

    private final CustomerApi customerApi;
    private final DataPermissionApi dataPermissionApi;

    public CustomerPoolRecycleScheduler(CustomerApi customerApi, DataPermissionApi dataPermissionApi) {
        this.customerApi = customerApi;
        this.dataPermissionApi = dataPermissionApi;
    }

    @Scheduled(cron = "${crm.customer.pool.recycle.cron:0 15 2 * * *}", zone = "UTC")
    public void runScheduledRecycle() {
        try {
            int total = dataPermissionApi.callWithSystemBypass(Set.of("customer"), () -> {
                int sum = 0;
                for (int round = 0; round < MAX_BATCHES_PER_RUN; round++) {
                    int count = customerApi.recycleExpiredCustomers(BATCH_SIZE);
                    sum += count;
                    if (count < BATCH_SIZE) {
                        break;
                    }
                }
                return sum;
            });
            if (total > 0) {
                log.info("公海超时自动回收完成，本次共回收 {} 位客户", total);
            }
        } catch (RuntimeException ex) {
            log.warn("公海超时自动回收执行异常，将在下个调度周期重试：{}", ex.getMessage());
        }
    }
}

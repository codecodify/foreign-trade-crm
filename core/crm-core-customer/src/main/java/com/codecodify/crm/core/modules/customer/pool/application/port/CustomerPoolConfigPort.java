package com.codecodify.crm.core.modules.customer.pool.application.port;

import com.codecodify.crm.core.modules.customer.pool.application.dto.PoolConfigView;

/**
 * 公海与私海额度规则配置只读查询端口。
 */
public interface CustomerPoolConfigPort {

    /** 查询当前公海规则配置视图。 */
    PoolConfigView getConfigView();
}

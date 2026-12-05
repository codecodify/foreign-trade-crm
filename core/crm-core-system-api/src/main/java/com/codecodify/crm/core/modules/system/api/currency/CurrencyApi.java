package com.codecodify.crm.core.modules.system.api.currency;

/**
 * 跨模块的企业币种设置查询接口。
 * 这里只提供读取：设置的维护入口在系统管理中，业务模块不负责修改主币种与固定汇率。
 */
public interface CurrencyApi {

    /**
     * 读取企业币种设置（全局只有一份）。
     * 主币种尚未设置时返回的 mainCurrency 为 null、固定汇率列表为空。
     */
    CurrencyConfigDto getCurrencyConfig();
}

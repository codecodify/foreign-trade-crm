package com.codecodify.crm.core.modules.system.api.company;

/**
 * 跨模块的企业抬头与收款银行账户只读查询接口。
 */
public interface CompanyProfileApi {

    /** 读取企业抬头信息及多币种收款银行账户列表。 */
    CompanyProfileDto getCompanyProfile();
}

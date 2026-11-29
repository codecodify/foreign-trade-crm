package com.codecodify.crm.core.modules.lead.api;

import com.codecodify.crm.core.modules.lead.api.dto.LeadCreateDto;
import com.codecodify.crm.core.modules.lead.api.dto.LeadDto;

import java.util.Optional;

/**
 * 外贸线索跨模块查询与创建接口。
 * 仅返回未删除的线索记录；供上游询盘（inquiry）及下游看板统计（statistics）模块调用。
 */
public interface LeadApi {

    /**
     * 按主键查询未删除的外贸线索；不存在或已删除时返回 {@link Optional#empty()}。
     */
    Optional<LeadDto> getLead(long id);

    /**
     * 新建外贸线索（供询盘转线索等跨模块流程调用）。
     *
     * @param command 线索创建参数
     * @return 新建线索 ID
     */
    long createLead(LeadCreateDto command);
}

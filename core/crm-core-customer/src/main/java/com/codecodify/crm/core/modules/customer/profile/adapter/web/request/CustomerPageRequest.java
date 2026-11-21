package com.codecodify.crm.core.modules.customer.profile.adapter.web.request;

import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerPageQuery;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerSceneType;
import com.codecodify.crm.core.modules.customer.support.web.binding.CustomerHttpIds;

/**
 * 私海客户分页与导出筛选请求。
 */
public record CustomerPageRequest(
        Integer pageNo,
        Integer pageSize,
        String sceneType,
        String keyword,
        String level,
        String stage,
        String countryCode,
        String source,
        String ownerUserId,
        String deptId,
        Boolean dealStatus,
        Boolean lockStatus) {

    public CustomerPageQuery toQuery() {
        Long parsedOwnerId = (ownerUserId == null || ownerUserId.isBlank())
                ? null
                : CustomerHttpIds.parseText(ownerUserId, "ownerUserId");
        Long parsedDeptId = (deptId == null || deptId.isBlank())
                ? null
                : CustomerHttpIds.parseText(deptId, "deptId");
        return new CustomerPageQuery(
                pageNo == null ? CustomerPageQuery.DEFAULT_PAGE_NO : pageNo,
                pageSize == null ? CustomerPageQuery.DEFAULT_PAGE_SIZE : pageSize,
                CustomerSceneType.fromCodeOrDefault(sceneType),
                keyword,
                level,
                stage,
                countryCode,
                source,
                parsedOwnerId,
                parsedDeptId,
                dealStatus,
                lockStatus);
    }
}

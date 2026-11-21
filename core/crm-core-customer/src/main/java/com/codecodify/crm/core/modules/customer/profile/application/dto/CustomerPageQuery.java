package com.codecodify.crm.core.modules.customer.profile.application.dto;

import com.codecodify.crm.core.common.pagination.PageSize;

/**
 * 私海客户分页与导出筛选条件。
 */
public record CustomerPageQuery(
        int pageNo,
        int pageSize,
        CustomerSceneType sceneType,
        String keyword,
        String level,
        String stage,
        String countryCode,
        String source,
        Long ownerUserId,
        Long deptId,
        Boolean dealStatus,
        Boolean lockStatus) {

    public static final int DEFAULT_PAGE_NO = 1;
    public static final int DEFAULT_PAGE_SIZE = PageSize.DEFAULT;

    public CustomerPageQuery {
        pageNo = pageNo <= 0 ? DEFAULT_PAGE_NO : pageNo;
        pageSize = PageSize.normalize(pageSize);
        sceneType = sceneType == null ? CustomerSceneType.ALL : sceneType;
    }

    public static CustomerPageQuery defaultQuery() {
        return new CustomerPageQuery(
                DEFAULT_PAGE_NO, DEFAULT_PAGE_SIZE, CustomerSceneType.ALL,
                null, null, null, null, null, null, null, null, null);
    }
}

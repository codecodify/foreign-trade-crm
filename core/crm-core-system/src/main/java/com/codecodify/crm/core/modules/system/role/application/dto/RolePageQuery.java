package com.codecodify.crm.core.modules.system.role.application.dto;

import com.codecodify.crm.core.common.pagination.PageSize;

/**
 * 角色分页查询条件。
 *
 * @param pageNo  页码，从 1 开始
 * @param pageSize 每页条数，最多 100
 * @param status  状态精确过滤，null 表示不过滤
 * @param keyword 编码或名称模糊关键字，空白表示不过滤
 */
public record RolePageQuery(int pageNo, int pageSize, Integer status, String keyword) {

    public static final int DEFAULT_PAGE_NO = 1;
    public static final int DEFAULT_PAGE_SIZE = PageSize.DEFAULT;

    public RolePageQuery {
        if (pageNo <= 0) {
            pageNo = DEFAULT_PAGE_NO;
        }
        pageSize = PageSize.normalize(pageSize);
    }
}

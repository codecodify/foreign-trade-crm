package com.codecodify.crm.core.modules.system.user.application.dto;

import com.codecodify.crm.core.common.pagination.PageSize;

/**
 * 用户分页查询条件。
 *
 * @param pageNo   页码，从 1 开始
 * @param pageSize 每页条数，最多 100
 * @param deptId   部门精确过滤，null 表示不过滤
 * @param status   状态精确过滤，null 表示不过滤
 * @param keyword  账号或显示名模糊关键字，空白表示不过滤
 */
public record UserPageQuery(int pageNo, int pageSize, Long deptId, Integer status, String keyword) {

    /** 页码默认值。 */
    public static final int DEFAULT_PAGE_NO = 1;
    /** 每页条数默认值。 */
    public static final int DEFAULT_PAGE_SIZE = PageSize.DEFAULT;

    /** 缺省或非正值用默认值，页大小超过上限时截到上限。 */
    public UserPageQuery {
        if (pageNo <= 0) {
            pageNo = DEFAULT_PAGE_NO;
        }
        pageSize = PageSize.normalize(pageSize);
    }
}

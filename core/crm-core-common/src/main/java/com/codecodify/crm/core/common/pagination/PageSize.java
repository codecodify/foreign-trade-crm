package com.codecodify.crm.core.common.pagination;

/** 在构造分页查询时统一页大小，确保总页数和偏移量使用相同值。 */
public final class PageSize {

    public static final int DEFAULT = 10;
    private static final int MAX = 100;

    private PageSize() {
    }

    public static int normalize(int requestedSize) {
        return requestedSize <= 0 ? DEFAULT : Math.min(requestedSize, MAX);
    }
}

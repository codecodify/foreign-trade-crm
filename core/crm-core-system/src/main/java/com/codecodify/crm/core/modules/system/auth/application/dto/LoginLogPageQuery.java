package com.codecodify.crm.core.modules.system.auth.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.common.pagination.PageSize;

import java.time.Instant;

/**
 * 登录日志分页查询条件。
 *
 * @param pageNo    页码，从 1 开始
 * @param pageSize  每页条数，最多 100
 * @param username  登录账号模糊过滤，空白表示不过滤
 * @param ip        登录 IP 模糊过滤，空白表示不过滤
 * @param success   是否成功过滤，null 表示不过滤
 * @param startTime 起始时间（含），null 表示不限
 * @param endTime   结束时间（含），null 表示不限
 */
public record LoginLogPageQuery(
        int pageNo,
        int pageSize,
        String username,
        String ip,
        Boolean success,
        Instant startTime,
        Instant endTime) {

    public static final int DEFAULT_PAGE_NO = 1;
    public static final int DEFAULT_PAGE_SIZE = PageSize.DEFAULT;

    public LoginLogPageQuery {
        if (pageNo <= 0) {
            pageNo = DEFAULT_PAGE_NO;
        }
        pageSize = PageSize.normalize(pageSize);
        if (startTime != null && endTime != null && startTime.isAfter(endTime)) {
            throw new InvalidParameterException("startTime 不能晚于 endTime");
        }
    }

    /** 返回无过滤条件的默认第一页查询。 */
    public static LoginLogPageQuery defaultQuery() {
        return new LoginLogPageQuery(DEFAULT_PAGE_NO, DEFAULT_PAGE_SIZE, null, null, null, null, null);
    }
}

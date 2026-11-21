package com.codecodify.crm.core.modules.system.auth.adapter.web.request;

import com.codecodify.crm.core.modules.system.auth.application.dto.LoginLogPageQuery;

import java.time.Instant;

/** 登录日志分页查询请求参数。 */
public record LoginLogPageRequest(
        Integer pageNo,
        Integer pageSize,
        String username,
        String ip,
        Boolean success,
        Instant startTime,
        Instant endTime) {

    /** 转换为应用查询对象；缺失分页参数使用默认值。 */
    public LoginLogPageQuery toQuery() {
        return new LoginLogPageQuery(
                pageNo == null ? LoginLogPageQuery.DEFAULT_PAGE_NO : pageNo,
                pageSize == null ? LoginLogPageQuery.DEFAULT_PAGE_SIZE : pageSize,
                username,
                ip,
                success,
                startTime,
                endTime);
    }
}

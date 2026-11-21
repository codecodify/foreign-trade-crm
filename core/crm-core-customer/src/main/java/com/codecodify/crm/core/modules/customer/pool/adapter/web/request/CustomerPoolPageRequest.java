package com.codecodify.crm.core.modules.customer.pool.adapter.web.request;

import com.codecodify.crm.core.common.pagination.PageSize;
import com.codecodify.crm.core.modules.customer.support.web.binding.StrictCustomerIntegerDeserializer;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * 公海客户与即将进公海预警分页查询请求参数。
 */
public record CustomerPoolPageRequest(
        @Size(max = 128, message = "关键字长度不能超过 128 个字符")
        String keyword,

        @Size(max = 4, message = "客户等级长度不能超过 4 个字符")
        String level,

        @Size(max = 32, message = "客户阶段长度不能超过 32 个字符")
        String stage,

        @Size(max = 8, message = "国家代码长度不能超过 8 个字符")
        String countryCode,

        @Size(max = 64, message = "客户来源长度不能超过 64 个字符")
        String source,

        @Min(value = 1, message = "页码最小为 1")
        @JsonDeserialize(using = StrictCustomerIntegerDeserializer.class)
        Integer pageNo,

        @Min(value = 1, message = "每页条数最小为 1")
        @Max(value = 100, message = "每页条数最大为 100")
        @JsonDeserialize(using = StrictCustomerIntegerDeserializer.class)
        Integer pageSize) {

    public int resolvedPageNo() {
        return pageNo == null ? 1 : pageNo;
    }

    public int resolvedPageSize() {
        return pageSize == null ? 20 : PageSize.normalize(pageSize);
    }
}

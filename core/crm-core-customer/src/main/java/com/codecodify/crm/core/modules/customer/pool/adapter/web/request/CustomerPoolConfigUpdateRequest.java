package com.codecodify.crm.core.modules.customer.pool.adapter.web.request;

import com.codecodify.crm.core.modules.customer.pool.application.dto.PoolConfigUpdateCommand;
import com.codecodify.crm.core.modules.customer.support.web.binding.StrictCustomerIntegerDeserializer;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * 更新公海与私海额度规则配置 HTTP 请求体。
 */
public record CustomerPoolConfigUpdateRequest(
        @NotNull(message = "enabled 不能为空")
        Boolean enabled,

        @NotNull(message = "defaultFollowExpireDays 不能为空")
        @Min(value = 1, message = "defaultFollowExpireDays 最小为 1")
        @Max(value = 3_650, message = "defaultFollowExpireDays 最大为 3650")
        @JsonDeserialize(using = StrictCustomerIntegerDeserializer.class)
        Integer defaultFollowExpireDays,

        @NotNull(message = "defaultDealExpireDays 不能为空")
        @Min(value = 1, message = "defaultDealExpireDays 最小为 1")
        @Max(value = 3_650, message = "defaultDealExpireDays 最大为 3650")
        @JsonDeserialize(using = StrictCustomerIntegerDeserializer.class)
        Integer defaultDealExpireDays,

        @NotBlank(message = "levelFollowDaysJson 不能为空")
        @Size(max = 255, message = "levelFollowDaysJson 长度不能超过 255 个字符")
        String levelFollowDaysJson,

        @NotNull(message = "notifyDays 不能为空")
        @Min(value = 1, message = "notifyDays 最小为 1")
        @Max(value = 90, message = "notifyDays 最大为 90")
        @JsonDeserialize(using = StrictCustomerIntegerDeserializer.class)
        Integer notifyDays,

        @NotNull(message = "cooldownDays 不能为空")
        @Min(value = 0, message = "cooldownDays 最小为 0")
        @Max(value = 365, message = "cooldownDays 最大为 365")
        @JsonDeserialize(using = StrictCustomerIntegerDeserializer.class)
        Integer cooldownDays,

        @NotNull(message = "maxOwnerCount 不能为空")
        @Min(value = 1, message = "maxOwnerCount 最小为 1")
        @Max(value = 100_000, message = "maxOwnerCount 最大为 100000")
        @JsonDeserialize(using = StrictCustomerIntegerDeserializer.class)
        Integer maxOwnerCount,

        @NotNull(message = "dealCountInLimit 不能为空")
        Boolean dealCountInLimit,

        @NotNull(message = "maxLockCount 不能为空")
        @Min(value = 0, message = "maxLockCount 最小为 0")
        @Max(value = 10_000, message = "maxLockCount 最大为 10000")
        @JsonDeserialize(using = StrictCustomerIntegerDeserializer.class)
        Integer maxLockCount,

        @NotNull(message = "maxClaimPerMonth 不能为空")
        @Min(value = 1, message = "maxClaimPerMonth 最小为 1")
        @Max(value = 100_000, message = "maxClaimPerMonth 最大为 100000")
        @JsonDeserialize(using = StrictCustomerIntegerDeserializer.class)
        Integer maxClaimPerMonth) {

    public PoolConfigUpdateCommand toCommand() {
        return new PoolConfigUpdateCommand(
                enabled,
                defaultFollowExpireDays,
                defaultDealExpireDays,
                levelFollowDaysJson,
                notifyDays,
                cooldownDays,
                maxOwnerCount,
                dealCountInLimit,
                maxLockCount,
                maxClaimPerMonth);
    }
}

package com.codecodify.crm.core.modules.customer.transfer.adapter.web.request;

import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.customer.support.web.binding.CustomerHttpIds;
import com.codecodify.crm.core.modules.customer.support.web.binding.StrictCustomerIdDeserializer;
import com.codecodify.crm.core.modules.customer.transfer.application.dto.CustomerTransferCommand;
import com.codecodify.crm.core.modules.customer.transfer.application.dto.OldOwnerPermissionStrategy;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 单个或批量转移私海客户负责人 HTTP 请求体。
 */
public record CustomerTransferRequest(
        List<String> customerIds,

        @JsonDeserialize(using = StrictCustomerIdDeserializer.class)
        Long customerId,

        @NotNull(message = "目标负责人 ID 不能为空")
        @JsonDeserialize(using = StrictCustomerIdDeserializer.class)
        Long targetOwnerUserId,

        String oldOwnerPermissionStrategy,

        Set<String> cascadeBizTypes,

        @Size(max = 255, message = "转移原因长度不能超过 255 个字符")
        String reason) {

    public CustomerTransferCommand toCommand() {
        List<Long> parsedIds = new ArrayList<>();
        if (customerIds != null) {
            for (String rawId : customerIds) {
                parsedIds.add(CustomerHttpIds.parsePositive(rawId, "customerIds"));
            }
        }
        if (customerId != null) {
            parsedIds.add(customerId);
        }
        if (parsedIds.isEmpty()) {
            throw new InvalidParameterException("customerIds 不能为空");
        }
        return new CustomerTransferCommand(
                parsedIds,
                targetOwnerUserId,
                OldOwnerPermissionStrategy.fromCodeOrDefault(oldOwnerPermissionStrategy),
                cascadeBizTypes,
                reason);
    }
}

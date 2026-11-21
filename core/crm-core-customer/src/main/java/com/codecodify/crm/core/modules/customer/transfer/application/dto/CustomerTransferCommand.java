package com.codecodify.crm.core.modules.customer.transfer.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 单个或批量转移私海客户负责人命令。
 */
public record CustomerTransferCommand(
        List<Long> customerIds,
        long targetOwnerUserId,
        OldOwnerPermissionStrategy oldOwnerPermissionStrategy,
        Set<String> cascadeBizTypes,
        String reason) {

    public CustomerTransferCommand {
        if (customerIds == null || customerIds.isEmpty()) {
            throw new InvalidParameterException("customerIds 不能为空");
        }
        for (Long id : customerIds) {
            if (id == null || id <= 0L) {
                throw new InvalidParameterException("customerIds 包含非法客户 ID");
            }
        }
        if (targetOwnerUserId <= 0L) {
            throw new InvalidParameterException("targetOwnerUserId 必须为正整数");
        }
        customerIds = List.copyOf(customerIds);
        oldOwnerPermissionStrategy = oldOwnerPermissionStrategy == null
                ? OldOwnerPermissionStrategy.REMOVE
                : oldOwnerPermissionStrategy;
        cascadeBizTypes = normalizeBizTypes(cascadeBizTypes);
        if (reason != null) {
            reason = reason.trim();
            if (reason.isEmpty()) {
                reason = null;
            } else if (reason.length() > 255) {
                throw new InvalidParameterException("转移原因长度不能超过 255 个字符");
            }
        }
    }

    private static Set<String> normalizeBizTypes(Collection<String> raw) {
        if (raw == null || raw.isEmpty()) {
            return Set.of();
        }
        Set<String> normalized = new LinkedHashSet<>();
        for (String item : raw) {
            if (item != null && !item.isBlank()) {
                normalized.add(item.trim().toLowerCase(Locale.ROOT));
            }
        }
        return Set.copyOf(normalized);
    }
}

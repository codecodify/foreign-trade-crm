package com.codecodify.crm.core.modules.infra.file.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.infra.InfraErrorCodes;
import com.codecodify.crm.core.modules.infra.api.file.BizAttachmentAccessChecker;
import com.codecodify.crm.core.modules.infra.file.domain.model.FilePolicy;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 按业务类型路由附件读写权限校验的注册中心（默认拒绝未登记业务类型）。
 */
@Component
class BizAttachmentAccessRegistry {

    private final Map<String, BizAttachmentAccessChecker> checkersByType;

    BizAttachmentAccessRegistry(List<BizAttachmentAccessChecker> checkers) {
        Map<String, BizAttachmentAccessChecker> map = new LinkedHashMap<>();
        if (checkers != null) {
            for (BizAttachmentAccessChecker checker : checkers) {
                String normalized = FilePolicy.normalizeBizType(checker.bizType());
                BizAttachmentAccessChecker previous = map.putIfAbsent(normalized, checker);
                if (previous != null) {
                    throw new IllegalStateException("重复注册附件权限校验器 bizType=" + normalized);
                }
            }
        }
        this.checkersByType = Map.copyOf(map);
    }

    void checkRead(String bizType, long bizId) {
        requireChecker(bizType, bizId).checkRead(bizId);
    }

    void checkWrite(String bizType, long bizId) {
        requireChecker(bizType, bizId).checkWrite(bizId);
    }

    private BizAttachmentAccessChecker requireChecker(String bizType, long bizId) {
        String normalized = FilePolicy.normalizeBizType(bizType);
        if (bizId <= 0L) {
            throw new InvalidParameterException("bizId 必须大于 0");
        }
        BizAttachmentAccessChecker checker = checkersByType.get(normalized);
        if (checker == null) {
            throw new BusinessException(InfraErrorCodes.ATTACHMENT_BIZ_TYPE_UNSUPPORTED);
        }
        return checker;
    }
}

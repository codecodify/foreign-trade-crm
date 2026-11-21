package com.codecodify.crm.core.modules.system.datapermission.application;

import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.system.api.user.UserApi;
import com.codecodify.crm.core.modules.system.datapermission.application.dto.BizMemberItem;
import com.codecodify.crm.core.modules.system.datapermission.application.port.BizMemberPort;
import com.codecodify.crm.core.modules.system.support.audit.AuditOperatorResolver;
import com.codecodify.crm.core.modules.system.support.transaction.SystemWriteTransactions;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** 业务记录协作成员（sys_biz_member）管理应用服务。 */
@Service
@RequiredArgsConstructor
public class BizMemberService {

    private static final int MAX_BIZ_TYPE_LENGTH = 32;

    private final BizMemberPort port;
    private final UserApi userApi;
    private final AuditOperatorResolver operatorResolver;
    private final Clock clock;
    private final SystemWriteTransactions writeTransactions;

    /** 添加或更新业务记录的协作成员权限级别，仅校验目标用户存在并记录当前审计人。 */
    public void addMember(String bizType, long bizId, long userId, int permissionLevel) {
        String normalizedBizType = requireValidBizType(bizType);
        requirePositiveId(bizId, "bizId");
        requirePositiveId(userId, "userId");
        if (permissionLevel != BizMemberItem.READ_WRITE && permissionLevel != BizMemberItem.READ_ONLY) {
            throw new InvalidParameterException("permissionLevel 仅支持 10（读写）或 20（只读）");
        }
        userApi.validateUsersExist(List.of(userId));
        long operator = operatorResolver.resolve();
        Instant now = clock.instant();
        writeTransactions.required(() ->
                port.upsert(normalizedBizType, bizId, userId, permissionLevel, operator, now));
    }

    /** 逻辑删除指定业务记录的协作成员；若不存在有效协作关系则无变更。 */
    public void removeMember(String bizType, long bizId, long userId) {
        String normalizedBizType = requireValidBizType(bizType);
        requirePositiveId(bizId, "bizId");
        requirePositiveId(userId, "userId");
        long operator = operatorResolver.resolve();
        Instant now = clock.instant();
        writeTransactions.required(() ->
                port.deleteByMember(normalizedBizType, bizId, userId, operator, now));
    }

    /** 查询指定业务记录的有效协作成员列表。 */
    public List<BizMemberItem> getMembers(String bizType, long bizId) {
        String normalizedBizType = requireValidBizType(bizType);
        requirePositiveId(bizId, "bizId");
        return port.findActiveMembers(normalizedBizType, bizId);
    }

    /** 查询指定用户在业务记录下的有效协作权限级别（10 读写、20 只读，无记录返回空）。 */
    public Optional<Integer> findPermissionLevel(String bizType, long bizId, long userId) {
        if (bizType == null || bizType.isBlank() || bizId <= 0 || userId <= 0) {
            return Optional.empty();
        }
        return port.findPermissionLevel(bizType.trim(), bizId, userId);
    }

    private static String requireValidBizType(String bizType) {
        if (bizType == null || bizType.isBlank() || bizType.trim().length() > MAX_BIZ_TYPE_LENGTH) {
            throw new InvalidParameterException("bizType 不能为空且长度不能超过 32");
        }
        return bizType.trim();
    }

    private static void requirePositiveId(long id, String field) {
        if (id <= 0) {
            throw new InvalidParameterException(field + " 必须大于 0");
        }
    }
}

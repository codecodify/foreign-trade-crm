package com.codecodify.crm.core.modules.system.user.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;
import com.codecodify.crm.core.modules.system.dept.application.port.DeptLeaderValidator;
import com.codecodify.crm.core.modules.system.support.status.EnableStatus;
import com.codecodify.crm.core.modules.system.user.application.port.UserQueryPort;
import com.codecodify.crm.core.modules.system.user.application.dto.UserView;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * 部门负责人有效性校验：加行锁查询目标用户，区分不存在与已禁用两种情况。
 */
@Service
public class UserLeaderValidator implements DeptLeaderValidator {

    /** 用户只读端口。 */
    private final UserQueryPort queries;

    public UserLeaderValidator(UserQueryPort queries) {
        this.queries = queries;
    }

    /** 校验负责人为存在且启用的用户，否则以用户域错误码拒绝。 */
    @Override
    public void validate(Long leaderUserId) {
        Optional<UserView> user = queries.getUserForUpdate(leaderUserId);
        user.ifPresentOrElse(UserLeaderValidator::requireEnabled,
                () -> { throw new BusinessException(SystemErrorCodes.USER_NOT_FOUND); });
    }

    /** 禁用用户不能登记为部门负责人。 */
    private static void requireEnabled(UserView user) {
        if (!EnableStatus.isEnabled(user.status())) {
            throw new BusinessException(SystemErrorCodes.USER_DISABLED);
        }
    }
}

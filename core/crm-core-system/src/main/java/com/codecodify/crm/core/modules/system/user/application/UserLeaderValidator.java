package com.codecodify.crm.core.modules.system.user.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;
import com.codecodify.crm.core.modules.system.dept.application.port.DeptLeaderValidator;
import com.codecodify.crm.core.modules.system.user.application.port.UserQueryPort;
import com.codecodify.crm.core.modules.system.user.application.dto.UserView;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * 部门负责人的用户有效性校验：以当前读锁定用户行，区分不存在与已禁用两种拒绝原因。
 * 注册本实现后，DeptApplicationService 在启动时选定唯一候选（Optional 单实现协议）。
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
        if (user.status() != 0) {
            throw new BusinessException(SystemErrorCodes.USER_DISABLED);
        }
    }
}

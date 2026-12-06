package com.codecodify.crm.core.modules.system.handover.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;
import com.codecodify.crm.core.modules.system.api.auth.CurrentUserAccessor;
import com.codecodify.crm.core.modules.system.api.auth.LoginUser;
import com.codecodify.crm.core.modules.system.api.handover.CustomerHandoverStrategy;
import com.codecodify.crm.core.modules.system.api.handover.UserOffboardingHandoverParticipant;
import com.codecodify.crm.core.modules.system.api.handover.UserOffboardingHandoverRequest;
import com.codecodify.crm.core.modules.system.api.handover.UserOffboardingHandoverResult;
import com.codecodify.crm.core.modules.system.api.user.UserApi;
import com.codecodify.crm.core.modules.system.api.user.UserDto;
import com.codecodify.crm.core.modules.system.handover.application.dto.UserHandoverAssetCountView;
import com.codecodify.crm.core.modules.system.handover.application.dto.UserHandoverExecuteCommand;
import com.codecodify.crm.core.modules.system.handover.application.dto.UserHandoverPreviewView;
import com.codecodify.crm.core.modules.system.handover.application.dto.UserHandoverResultView;
import com.codecodify.crm.core.modules.system.support.transaction.SystemWriteTransactions;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * 员工离职工作一键交接应用服务：
 * <ul>
 *     <li>交接前统计离职员工名下私海客户、跟进中线索、进行中询盘及待处理任务数量；</li>
 *     <li>同事务按确定顺序调用各业务域 {@link UserOffboardingHandoverParticipant} 完成全量移交或退回公海；</li>
 *     <li>按需在同一事务内禁用离职员工账号并吊销其全部会话，避免留下无人跟进的记录及离职人员继续登录风险。</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class UserHandoverService {

    private static final List<String> BIZ_TYPE_ORDER = List.of("customer", "lead", "inquiry", "activity_task");

    private final UserApi userApi;
    private final CurrentUserAccessor currentUserAccessor;
    private final List<UserOffboardingHandoverParticipant> participants;
    private final SystemWriteTransactions writeTransactions;

    /** 统计指定员工名下的活跃待交接业务记录数量。 */
    @Transactional(readOnly = true)
    public UserHandoverPreviewView preview(long fromUserId) {
        if (fromUserId <= 0L) {
            throw new InvalidParameterException("fromUserId 必须大于 0");
        }
        UserDto sourceUser = userApi.getUser(fromUserId)
                .orElseThrow(() -> new BusinessException(SystemErrorCodes.USER_NOT_FOUND));

        List<UserHandoverAssetCountView> counts = new ArrayList<>();
        long total = 0L;
        for (UserOffboardingHandoverParticipant participant : orderedParticipants()) {
            long pending = Math.max(0L, participant.countPendingAssets(fromUserId));
            total += pending;
            counts.add(new UserHandoverAssetCountView(
                    participant.bizType(),
                    participant.displayName(),
                    pending));
        }
        return new UserHandoverPreviewView(
                sourceUser.id(),
                sourceUser.nickname(),
                sourceUser.status(),
                total,
                counts);
    }

    /** 同事务执行员工离职工作一键交接，并按选项同步禁用离职账号与吊销会话。 */
    public UserHandoverResultView execute(UserHandoverExecuteCommand command) {
        Objects.requireNonNull(command, "UserHandoverExecuteCommand 不能为空");
        if (command.fromUserId() == command.targetUserId()) {
            throw new BusinessException(SystemErrorCodes.USER_HANDOVER_SAME_USER);
        }
        if (command.disableSourceUser()) {
            long currentUserId = currentUserAccessor.getCurrentUser().map(LoginUser::id).orElse(0L);
            if (currentUserId == command.fromUserId()) {
                throw new BusinessException(SystemErrorCodes.USER_HANDOVER_SELF_DISABLE_FORBIDDEN);
            }
        }

        userApi.getUser(command.fromUserId())
                .orElseThrow(() -> new BusinessException(SystemErrorCodes.USER_NOT_FOUND));
        UserDto targetUser = userApi.getUser(command.targetUserId())
                .filter(user -> user.status() == 0)
                .orElseThrow(() -> new BusinessException(SystemErrorCodes.USER_HANDOVER_TARGET_DISABLED));

        CustomerHandoverStrategy strategy = parseCustomerStrategy(command.customerStrategy());
        var request = new UserOffboardingHandoverRequest(
                command.fromUserId(),
                targetUser.id(),
                targetUser.deptId(),
                strategy,
                command.reason());

        return writeTransactions.required(() -> {
            List<UserHandoverResultView.TransferredAssetItem> results = new ArrayList<>();
            long totalTransferred = 0L;
            for (UserOffboardingHandoverParticipant participant : orderedParticipants()) {
                UserOffboardingHandoverResult result = participant.handover(request);
                if (result != null) {
                    results.add(new UserHandoverResultView.TransferredAssetItem(
                            result.bizType(),
                            result.displayName(),
                            result.transferredCount()));
                    totalTransferred += result.transferredCount();
                }
            }
            if (command.disableSourceUser()) {
                userApi.disableUser(command.fromUserId());
            }
            return new UserHandoverResultView(
                    command.fromUserId(),
                    command.targetUserId(),
                    command.disableSourceUser(),
                    totalTransferred,
                    results);
        });
    }

    private static CustomerHandoverStrategy parseCustomerStrategy(String raw) {
        return switch (raw) {
            case "TRANSFER_TO_USER" -> CustomerHandoverStrategy.TRANSFER_TO_USER;
            case "RETURN_TO_POOL" -> CustomerHandoverStrategy.RETURN_TO_POOL;
            default -> throw new InvalidParameterException(
                    "customerStrategy 仅支持 TRANSFER_TO_USER 或 RETURN_TO_POOL");
        };
    }

    private List<UserOffboardingHandoverParticipant> orderedParticipants() {
        return participants.stream()
                .sorted(Comparator.comparingInt(p -> {
                    int idx = BIZ_TYPE_ORDER.indexOf(p.bizType());
                    return idx >= 0 ? idx : BIZ_TYPE_ORDER.size();
                }))
                .toList();
    }
}

package com.codecodify.crm.core.modules.system.user.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;
import com.codecodify.crm.core.modules.system.user.application.dto.CreatedUser;
import com.codecodify.crm.core.modules.system.user.application.dto.UserCreateCommand;
import com.codecodify.crm.core.modules.system.user.application.dto.UserPageQuery;
import com.codecodify.crm.core.modules.system.user.application.dto.UserPageView;
import com.codecodify.crm.core.modules.system.user.application.dto.UserSimpleView;
import com.codecodify.crm.core.modules.system.user.application.dto.UserUpdateCommand;
import com.codecodify.crm.core.modules.system.user.application.dto.UserView;
import com.codecodify.crm.core.modules.system.user.application.port.UserDeptPort;
import com.codecodify.crm.core.modules.system.user.application.port.UserQueryPort;
import com.codecodify.crm.core.modules.system.user.application.port.UserTokenPort;
import com.codecodify.crm.core.modules.system.user.domain.model.Nickname;
import com.codecodify.crm.core.modules.system.user.domain.model.User;
import com.codecodify.crm.core.modules.system.user.domain.model.UserStatus;
import com.codecodify.crm.core.modules.system.user.domain.model.WorkTime;
import com.codecodify.crm.core.modules.system.user.domain.repository.UserRepository;
import com.codecodify.crm.core.modules.system.support.audit.AuditOperatorResolver;
import com.codecodify.crm.core.modules.system.support.transaction.SystemWriteTransactions;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * 用户用例与事务编排。锁顺序与部门子域一致：先锁部门行、再锁用户行，
 * 部门校验经 UserDeptPort 锁定读，会话吊销经 UserTokenPort 与写操作同事务。
 * BCrypt 哈希由本层生成与校验，领域聚合只持有哈希字符串。
 */
@Service
public class UserApplicationService {

    /** 随机初始密码长度。 */
    static final int RANDOM_PASSWORD_LENGTH = 12;
    /** 随机初始密码字符集。 */
    private static final String RANDOM_PASSWORD_CHARS =
            "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789";
    /** BCrypt 明文字节长度上限，超长直接拒绝而不是静默截断。 */
    private static final int PASSWORD_MAX_BYTES = 72;
    private static final int PASSWORD_MIN_LENGTH = 6;

    /** 用户写仓储。 */
    private final UserRepository repository;
    /** 用户只读查询端口。 */
    private final UserQueryPort queries;
    /** 部门挂靠锁定读端口。 */
    private final UserDeptPort deptPort;
    /** 可选会话端口；认证子域落地前视为无人持有会话。 */
    private final Optional<UserTokenPort> tokens;
    /** 密码哈希器（BCrypt）。 */
    private final PasswordEncoder passwordEncoder;
    /** 统一审计时刻。 */
    private final Clock clock;
    /** 可信操作人来源；改密等自助操作从该来源取当前身份。 */
    private final AuditOperatorResolver operatorResolver;
    /** 创建和更新共用的资料输入约束。 */
    private final UserProfileValidator profileValidator;
    private final SystemWriteTransactions writeTransactions;
    /** 随机初始密码来源。 */
    private final SecureRandom secureRandom = new SecureRandom();

    public UserApplicationService(UserRepository repository, UserQueryPort queries, UserDeptPort deptPort,
                                  Optional<UserTokenPort> tokens, PasswordEncoder passwordEncoder,
                                  Clock clock, AuditOperatorResolver operatorResolver,
                                  UserProfileValidator profileValidator, SystemWriteTransactions writeTransactions) {
        this.repository = repository;
        this.queries = queries;
        this.deptPort = deptPort;
        this.tokens = tokens;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
        this.operatorResolver = operatorResolver;
        this.profileValidator = profileValidator;
        this.writeTransactions = writeTransactions;
    }

    /**
     * 新建账号：先锁定并校验部门启用状态，再预检账号唯一；并发撞唯一索引时
     * 统一翻译为业务错误。初始密码未提供时安全随机生成，明文只随本结果返回一次。
     */
    @Transactional
    public CreatedUser createUser(UserCreateCommand command) {
        profileValidator.validate(command.email(), command.mobile(), command.remark());
        String initialPassword = resolveInitialPassword(command.password());
        if (command.deptId() != null) {
            validateDeptAssignable(command.deptId());
        }
        if (queries.existsActiveUsername(command.username())) {
            throw new BusinessException(SystemErrorCodes.USER_USERNAME_EXISTS);
        }
        User user = User.newInstance(command.username(), passwordEncoder.encode(initialPassword),
                command.nickname(), command.deptId(), command.email(), command.mobile(),
                new User.LocalTimePair(command.workStartTime(), command.workEndTime()),
                Boolean.TRUE.equals(command.passwordChangeRequired()),
                command.status() == null ? 0 : command.status(), command.remark());
        long id;
        try {
            id = repository.create(user, operatorResolver.resolve(), clock.instant());
        } catch (DuplicateKeyException exception) {
            // 并发创建同名账号时由 (username, deleted_millis) 唯一索引兜底。
            throw new BusinessException(SystemErrorCodes.USER_USERNAME_EXISTS);
        }
        return new CreatedUser(id, initialPassword);
    }

    /** 资料更新：字段存在性只在应用层解释；显式挂靠新部门先锁定校验，再锁目标用户行。 */
    @Transactional
    public boolean updateUser(UserUpdateCommand command) {
        profileValidator.validate(command.email().supplied() ? command.email().value() : null,
                command.mobile().supplied() ? command.mobile().value() : null,
                command.remark().supplied() ? command.remark().value() : null);
        if (command.deptId().supplied() && command.deptId().value() != null) {
            validateDeptAssignable(command.deptId().value());
        }
        User user = lockOrThrow(command.id());
        if (command.nickname().supplied()) {
            user.rename(new Nickname(command.nickname().value()));
        }
        if (command.deptId().supplied()) {
            user.assignDept(command.deptId().value());
        }
        if (command.email().supplied()) {
            user.changeEmail(command.email().value());
        }
        if (command.mobile().supplied()) {
            user.changeMobile(command.mobile().value());
        }
        if (command.remark().supplied()) {
            user.changeRemark(command.remark().value());
        }
        if (command.workStartTime().supplied()) {
            user.changeWorkTime(new WorkTime(
                    command.workStartTime().value(), command.workEndTime().value()));
        }
        if (!repository.update(user, operatorResolver.resolve(), clock.instant())) {
            throw new BusinessException(SystemErrorCodes.USER_NOT_FOUND);
        }
        return true;
    }

    /** 启用/禁用；禁用与吊销全部会话同事务，离职冻结与 UserApi.disableUser 复用本入口。 */
    @Transactional
    public boolean updateUserStatus(long id, int statusCode) {
        UserStatus status = UserStatus.fromCode(statusCode);
        User user = lockOrThrow(id);
        user.changeStatus(status);
        if (!repository.update(user, operatorResolver.resolve(), clock.instant())) {
            throw new BusinessException(SystemErrorCodes.USER_NOT_FOUND);
        }
        if (status == UserStatus.DISABLED) {
            tokens.ifPresent(port -> port.revokeAll(id));
        }
        return true;
    }

    /** 逻辑删除：默认只禁用不删除；命中有效会话或部门负责人引用即拒绝。 */
    public void deleteUser(long id) {
        writeTransactions.required(() -> {
            deleteUserInTransaction(id);
            return null;
        });
    }

    private void deleteUserInTransaction(long id) {
        if (queries.hasDeptLeaderReferenceForUpdate(id)) {
            throw new BusinessException(SystemErrorCodes.USER_REFERENCED_AS_DEPT_LEADER);
        }
        lockOrThrow(id);
        if (tokens.map(port -> port.hasActiveToken(id)).orElse(false)) {
            throw new BusinessException(SystemErrorCodes.USER_DELETE_TOKEN_ACTIVE);
        }
        Instant now = clock.instant().truncatedTo(ChronoUnit.MILLIS);
        if (!repository.delete(id, operatorResolver.resolve(), now)) {
            throw new BusinessException(SystemErrorCodes.USER_NOT_FOUND);
        }
    }

    /** 修改自己的密码：身份只取自审计来源，不信任请求参数；同事务清除待改密标志并吊销会话。 */
    @Transactional
    public void updateOwnPassword(String oldPassword, String newPassword) {
        requireAcceptablePassword(newPassword, "newPassword");
        requireBcryptInput(oldPassword, "oldPassword");
        long selfId = operatorResolver.resolve();
        User user = lockOrThrow(selfId);
        if (!passwordEncoder.matches(oldPassword, user.password())) {
            throw new BusinessException(SystemErrorCodes.USER_OLD_PASSWORD_MISMATCH);
        }
        user.changePassword(passwordEncoder.encode(newPassword));
        if (!repository.update(user, selfId, clock.instant())) {
            throw new BusinessException(SystemErrorCodes.USER_NOT_FOUND);
        }
        tokens.ifPresent(port -> port.revokeAll(selfId));
    }

    /** 强制下线：吊销目标用户全部会话；认证子域落地前是幂等空操作。 */
    @Transactional
    public void revokeUserTokens(long userId) {
        lockOrThrow(userId);
        tokens.ifPresent(port -> port.revokeAll(userId));
    }

    /** 查询单个用户视图；含禁用用户。 */
    @Transactional(readOnly = true)
    public Optional<UserView> getUser(long id) {
        return queries.getUser(id);
    }

    /** 批量查询用户视图；含禁用用户，ID 为空时返回空列表。 */
    @Transactional(readOnly = true)
    public List<UserView> getUsers(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return List.copyOf(queries.getUsers(ids));
    }

    /** 查询挂靠给定部门的用户视图（含禁用）。 */
    @Transactional(readOnly = true)
    public List<UserView> getUsersByDeptIds(Collection<Long> deptIds) {
        if (deptIds == null || deptIds.isEmpty()) {
            return List.of();
        }
        return List.copyOf(queries.getUsersByDeptIds(deptIds));
    }

    /** 校验每个 ID 都存在且启用；供新引用写入前的强校验。 */
    @Transactional(readOnly = true)
    public void validateUsersExist(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        Set<Long> distinct = Set.copyOf(ids);
        if (!queries.findEnabledIds(distinct).containsAll(distinct)) {
            throw new BusinessException(SystemErrorCodes.USER_NOT_FOUND);
        }
    }

    /** 分页查询用户。 */
    @Transactional(readOnly = true)
    public UserPageView getUserPage(UserPageQuery query) {
        return queries.getUserPage(query);
    }

    /** 查询启用用户的精简列表。 */
    @Transactional(readOnly = true)
    public List<UserSimpleView> getSimpleUsers() {
        return List.copyOf(queries.getSimpleUsers());
    }

    /** 锁定读部门并校验存在、启用；写事务内当前读，不使用 RR 旧快照。 */
    private void validateDeptAssignable(long deptId) {
        var dept = deptPort.lockDeptForUpdate(deptId)
                .orElseThrow(() -> new BusinessException(SystemErrorCodes.USER_DEPT_NOT_FOUND));
        if (dept.status() != 0) {
            throw new BusinessException(SystemErrorCodes.USER_DEPT_DISABLED);
        }
    }

    /** 加行锁读取用户，不存在或已删除时抛统一错误。 */
    private User lockOrThrow(long id) {
        return repository.lockById(id).orElseThrow(() -> new BusinessException(SystemErrorCodes.USER_NOT_FOUND));
    }

    /** 解析初始密码：未提供时生成随机密码；提供时校验长度限制。 */
    private String resolveInitialPassword(String provided) {
        if (provided == null) {
            StringBuilder builder = new StringBuilder(RANDOM_PASSWORD_LENGTH);
            for (int i = 0; i < RANDOM_PASSWORD_LENGTH; i++) {
                builder.append(RANDOM_PASSWORD_CHARS.charAt(secureRandom.nextInt(RANDOM_PASSWORD_CHARS.length())));
            }
            return builder.toString();
        }
        requireAcceptablePassword(provided, "password");
        return provided;
    }

    /** 新密码共用 HTTP 的字符下限，并限制 BCrypt 的 UTF-8 字节长度。 */
    private void requireAcceptablePassword(String password, String field) {
        requireBcryptInput(password, field);
        if (password.length() < PASSWORD_MIN_LENGTH) {
            throw new IllegalArgumentException(field + " 至少 " + PASSWORD_MIN_LENGTH + " 个字符");
        }
    }

    /** 旧密码允许历史短密码，以便改为合规新密码；所有 BCrypt 输入均禁止截断。 */
    private void requireBcryptInput(String password, String field) {
        if (password == null || password.isBlank()) {
            throw new IllegalArgumentException(field + " 不能为空");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > PASSWORD_MAX_BYTES) {
            throw new IllegalArgumentException(field + " 最长 " + PASSWORD_MAX_BYTES + " 字节");
        }
    }
}

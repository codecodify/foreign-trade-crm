package com.codecodify.crm.core.modules.system.user.infrastructure.persistence;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.codecodify.crm.core.modules.system.user.application.dto.DeptFact;
import com.codecodify.crm.core.modules.system.user.application.dto.UserCredential;
import com.codecodify.crm.core.modules.system.user.application.dto.UserPageQuery;
import com.codecodify.crm.core.modules.system.user.application.dto.UserPageView;
import com.codecodify.crm.core.modules.system.user.application.dto.UserSimpleView;
import com.codecodify.crm.core.modules.system.user.application.dto.UserView;
import com.codecodify.crm.core.modules.system.user.application.port.UserDeptPort;
import com.codecodify.crm.core.modules.system.user.application.port.UserQueryPort;
import com.codecodify.crm.core.modules.system.user.domain.model.User;
import com.codecodify.crm.core.modules.system.user.domain.repository.UserRepository;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** 领域仓储、应用查询端口与部门引用端口的 MyBatis 适配；ORM 对象只在基础设施内使用。 */
@Repository
public class UserPersistenceAdapter implements UserRepository, UserQueryPort, UserDeptPort {

    /** 用户表 Mapper。 */
    private final UserMapper mapper;

    public UserPersistenceAdapter(UserMapper mapper) {
        this.mapper = mapper;
    }

    /** 加行锁读取未删除用户，并转为领域聚合。 */
    @Override
    public Optional<User> lockById(long id) {
        return Optional.ofNullable(mapper.selectByIdForUpdate(id)).map(UserPersistenceAdapter::toDomain);
    }

    /** 插入新用户并返回数据库分配的雪花 ID。 */
    @Override
    public long create(User user, long operator, Instant now) {
        if (user.id() != null) {
            throw new IllegalArgumentException("新建用户不能已有 ID");
        }
        UserPO row = new UserPO();
        row.setUsername(user.username().value());
        row.setPassword(user.password());
        row.setNickname(user.nickname().value());
        row.setDeptId(user.deptId());
        row.setEmail(user.email());
        row.setMobile(user.mobile());
        if (user.workTime().overridden()) {
            row.setWorkStartTime(user.workTime().requireStart());
            row.setWorkEndTime(user.workTime().requireEnd());
        }
        row.setPasswordChangeRequired(user.passwordChangeRequired());
        row.setStatus(user.status().code());
        row.setRemark(user.remark());
        row.setCreator(operator);
        row.setCreateTime(now);
        row.setUpdater(operator);
        row.setUpdateTime(now);
        if (mapper.insert(row) != 1 || row.getId() == null) {
            throw new IllegalStateException("用户插入未返回有效 ID");
        }
        return row.getId();
    }

    /** 只更新本次变更字段及更新审计，无有效行时返回 false。 */
    @Override
    public boolean update(User user, long operator, Instant now) {
        var update = Wrappers.<UserPO>lambdaUpdate().eq(UserPO::getId, user.persistedId());
        Set<User.Change> changes = user.changes();
        for (User.Change change : User.Change.values()) {
            if (!changes.contains(change)) {
                continue;
            }
            switch (change) {
                case NICKNAME -> update.set(UserPO::getNickname, user.nickname().value());
                case DEPT_ID -> update.set(UserPO::getDeptId, user.deptId());
                case EMAIL -> update.set(UserPO::getEmail, user.email());
                case MOBILE -> update.set(UserPO::getMobile, user.mobile());
                case WORK_TIME -> {
                    update.set(UserPO::getWorkStartTime,
                            user.workTime().overridden() ? user.workTime().requireStart() : null);
                    update.set(UserPO::getWorkEndTime,
                            user.workTime().overridden() ? user.workTime().requireEnd() : null);
                }
                case PASSWORD -> update.set(UserPO::getPassword, user.password());
                case PASSWORD_CHANGE_REQUIRED ->
                        update.set(UserPO::getPasswordChangeRequired, user.passwordChangeRequired());
                case STATUS -> update.set(UserPO::getStatus, user.status().code());
                case REMARK -> update.set(UserPO::getRemark, user.remark());
            }
        }
        update.set(UserPO::getUpdater, operator).set(UserPO::getUpdateTime, now);
        return mapper.update(null, update) > 0;
    }

    /** 逻辑删除并写入删除审计，无有效行时返回 false。 */
    @Override
    public boolean delete(long id, long operator, Instant now) {
        return mapper.logicalDeleteWithAudit(id, operator, now, now.toEpochMilli()) > 0;
    }

    /** 查询单个用户视图（含禁用）。 */
    @Override
    public Optional<UserView> getUser(long id) {
        return Optional.ofNullable(mapper.selectById(id)).map(UserPersistenceAdapter::toView);
    }

    /** 加行锁当前读用户视图（含禁用）。 */
    @Override
    public Optional<UserView> getUserForUpdate(long id) {
        return Optional.ofNullable(mapper.selectByIdForUpdate(id)).map(UserPersistenceAdapter::toView);
    }

    /** 批量查询用户视图（含禁用），按 ID 升序。 */
    @Override
    public List<UserView> getUsers(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return mapper.selectByIds(ids).stream().map(UserPersistenceAdapter::toView).toList();
    }

    /** 查询挂靠给定部门的用户视图（含禁用）。 */
    @Override
    public List<UserView> getUsersByDeptIds(Collection<Long> deptIds) {
        if (deptIds == null || deptIds.isEmpty()) {
            return List.of();
        }
        return mapper.selectByDeptIds(deptIds).stream().map(UserPersistenceAdapter::toView).toList();
    }

    /** 返回给定 ID 中存在、未删除且启用的集合。 */
    @Override
    public Set<Long> findEnabledIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Set.of();
        }
        return Set.copyOf(mapper.selectEnabledIds(Set.copyOf(ids)));
    }

    /** 分页查询：部门/状态精确、账号与显示名模糊，按 ID 升序。 */
    @Override
    public UserPageView getUserPage(UserPageQuery request) {
        UserPageQuery query = request == null
                ? new UserPageQuery(UserPageQuery.DEFAULT_PAGE_NO, UserPageQuery.DEFAULT_PAGE_SIZE, null, null, null)
                : request;
        var condition = Wrappers.<UserPO>lambdaQuery()
                .eq(query.deptId() != null, UserPO::getDeptId, query.deptId())
                .eq(query.status() != null, UserPO::getStatus, query.status());
        if (StringUtils.hasText(query.keyword())) {
            String keyword = query.keyword().trim();
            condition.and(match -> match.like(UserPO::getUsername, keyword).or().like(UserPO::getNickname, keyword));
        }
        condition.orderByAsc(UserPO::getId);
        Page<UserPO> page = mapper.selectPage(Page.of(query.pageNo(), query.pageSize()), condition);
        return new UserPageView(page.getTotal(), page.getRecords().stream().map(UserPersistenceAdapter::toView).toList());
    }

    /** 查询启用用户的精简列表，按 ID 升序。 */
    @Override
    public List<UserSimpleView> getSimpleUsers() {
        return mapper.selectList(Wrappers.<UserPO>lambdaQuery()
                        .eq(UserPO::getStatus, 0).orderByAsc(UserPO::getId)).stream()
                .map(row -> new UserSimpleView(row.getId(), row.getNickname()))
                .toList();
    }

    /** 是否存在未删除的同名登录账号。 */
    @Override
    public boolean existsActiveUsername(String username) {
        return mapper.selectActiveIdByUsername(username) != null;
    }

    /** 返回未删除的同名登录账号 ID；不存在返回空。 */
    @Override
    public Optional<Long> findActiveIdByUsername(String username) {
        return Optional.ofNullable(mapper.selectActiveIdByUsername(username));
    }

    /** 按账号查询登录凭据投影（含密码哈希）；仅供认证子域，不用于普通查询。 */
    @Override
    public Optional<UserCredential> findCredentialByUsername(String username) {
        return Optional.ofNullable(mapper.selectCredentialByUsername(username));
    }

    /** 加行锁当前读登录凭据投影；供登录与禁用竞争下复核状态。 */
    @Override
    public Optional<UserCredential> lockCredentialById(long id) {
        return Optional.ofNullable(mapper.selectCredentialByIdForUpdate(id));
    }

    /** 删除保护：用户是否仍被未删除部门登记为负责人（锁定命中的部门行）。 */
    @Override
    public boolean hasDeptLeaderReferenceForUpdate(long userId) {
        return mapper.selectLeaderDeptIdForUpdate(userId) != null;
    }

    /** 部门删除守卫：部门下是否存在启用用户（锁定命中的用户行）。 */
    @Override
    public boolean hasEnabledUserInDeptForUpdate(long deptId) {
        return mapper.selectEnabledUserIdByDeptForUpdate(deptId) != null;
    }

    /** 加行锁当前读部门事实，供用户挂靠校验。 */
    @Override
    public Optional<DeptFact> lockDeptForUpdate(long deptId) {
        return Optional.ofNullable(mapper.selectDeptForUpdate(deptId));
    }

    /** 持久化对象转领域聚合。 */
    private static User toDomain(UserPO row) {
        return User.restore(row.getId(), row.getUsername(), row.getPassword(), row.getNickname(),
                row.getDeptId(), row.getEmail(), row.getMobile(),
                new User.LocalTimePair(row.getWorkStartTime(), row.getWorkEndTime()),
                Boolean.TRUE.equals(row.getPasswordChangeRequired()), row.getStatus(), row.getRemark());
    }

    /** 持久化对象转查询视图。 */
    private static UserView toView(UserPO row) {
        return new UserView(row.getId(), row.getUsername(), row.getNickname(), row.getDeptId(),
                row.getEmail(), row.getMobile(), row.getWorkStartTime(), row.getWorkEndTime(),
                Boolean.TRUE.equals(row.getPasswordChangeRequired()), row.getStatus(),
                row.getRemark(), row.getCreateTime());
    }
}

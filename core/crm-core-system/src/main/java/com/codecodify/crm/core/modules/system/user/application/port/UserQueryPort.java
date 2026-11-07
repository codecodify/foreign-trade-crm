package com.codecodify.crm.core.modules.system.user.application.port;

import com.codecodify.crm.core.modules.system.user.application.dto.UserCredential;
import com.codecodify.crm.core.modules.system.user.application.dto.UserPageQuery;
import com.codecodify.crm.core.modules.system.user.application.dto.UserPageView;
import com.codecodify.crm.core.modules.system.user.application.dto.UserSimpleView;
import com.codecodify.crm.core.modules.system.user.application.dto.UserView;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * 用户只读端口；排除已删除行，普通查询保留禁用用户，集合返回不可变快照。
 * 以 ForUpdate 结尾的方法为有界当前读，调用方必须处于需要行锁的写事务内。
 */
public interface UserQueryPort {

    /** 按 ID 查询用户视图；含禁用用户。 */
    Optional<UserView> getUser(long id);

    /** 加行锁当前读用户视图；用于部门负责人校验等跨子域引用保护，禁用用户仍返回。 */
    Optional<UserView> getUserForUpdate(long id);

    /** 批量查询用户视图；含禁用用户，缺失与已删除 ID 被跳过。 */
    List<UserView> getUsers(Collection<Long> ids);

    /** 查询挂靠任一给定部门的用户视图（含禁用）；不含未分配部门的用户。 */
    List<UserView> getUsersByDeptIds(Collection<Long> deptIds);

    /** 只投影给定 ID 中存在、未删除且启用的 ID；不以存在性代替启用校验。 */
    Set<Long> findEnabledIds(Collection<Long> ids);

    /** 分页查询：部门/状态精确、账号与显示名模糊，按 ID 升序。 */
    UserPageView getUserPage(UserPageQuery query);

    /** 查询全部启用用户的精简列表（id+nickname），按 ID 升序；供登录后的下拉场景。 */
    List<UserSimpleView> getSimpleUsers();

    /** 是否存在未删除的同名登录账号；并发下的最终一致性由唯一索引兜底。 */
    boolean existsActiveUsername(String username);

    /** 返回未删除的同名登录账号 ID；不存在返回空。供管理员初始化等幂等编排。 */
    Optional<Long> findActiveIdByUsername(String username);

    /** 按账号查询未删除用户的登录凭据投影（含密码哈希）；不存在返回空。仅供认证子域。 */
    Optional<UserCredential> findCredentialByUsername(String username);

    /** 加行锁当前读登录凭据投影；供登录与禁用竞争下复核状态，禁用/删除用户仍返回事实。 */
    Optional<UserCredential> lockCredentialById(long id);

    /**
     * 有界当前读：检查用户是否仍被未删除部门登记为负责人（锁定命中的部门行）。
     * 供删除用户前的引用保护使用，锁顺序为先部门行后用户行。
     */
    boolean hasDeptLeaderReferenceForUpdate(long userId);

    /**
     * 有界当前读：检查部门下是否存在启用且未删除的用户（锁定命中的用户行）。
     * 供部门删除守卫使用；调用方必须已锁定部门行。
     */
    boolean hasEnabledUserInDeptForUpdate(long deptId);
}

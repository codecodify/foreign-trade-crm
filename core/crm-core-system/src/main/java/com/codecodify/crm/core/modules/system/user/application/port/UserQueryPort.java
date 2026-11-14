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
 * 用户只读查询端口：自动过滤已删除记录，普通查询保留禁用用户，集合返回不可变结果。
 * 以 ForUpdate 结尾的方法会加行锁实时查询最新行，调用方必须在写事务内调用。
 */
public interface UserQueryPort {

    /** 按 ID 查询用户视图；含禁用用户。 */
    Optional<UserView> getUser(long id);

    /** 加行锁查询用户视图（包含禁用用户），用于部门负责人校验等并发引用保护。 */
    Optional<UserView> getUserForUpdate(long id);

    /** 批量查询用户视图；含禁用用户，缺失与已删除 ID 被跳过。 */
    List<UserView> getUsers(Collection<Long> ids);

    /** 查询挂靠任一给定部门的用户视图（含禁用）；不含未分配部门的用户。 */
    List<UserView> getUsersByDeptIds(Collection<Long> deptIds);

    /** 过滤出给定 ID 中存在、未删除且处于启用状态的用户 ID 集合。 */
    Set<Long> findEnabledIds(Collection<Long> ids);

    /** 分页查询：部门/状态精确、账号与显示名模糊，按 ID 升序。 */
    UserPageView getUserPage(UserPageQuery query);

    /** 查询全部启用用户的精简列表（id+nickname），按 ID 升序；供登录后的下拉场景。 */
    List<UserSimpleView> getSimpleUsers();

    /** 是否存在未删除的同名登录账号；并发下的最终一致性由唯一索引兜底。 */
    boolean existsActiveUsername(String username);

    /** 返回未删除的同名登录账号 ID；不存在返回空（可用于管理员初始化时的幂等检查）。 */
    Optional<Long> findActiveIdByUsername(String username);

    /**
     * 对已锁定的用户行实时比对登录名（遵循用户表的字符排序规则）。
     */
    boolean matchesActiveUsernameForUpdate(long id, String username);

    /** 按账号查询未删除用户的登录凭据（含密码哈希），仅限认证逻辑使用；不存在返回空。 */
    Optional<UserCredential> findCredentialByUsername(String username);

    /** 按用户 ID 无锁查询未删除用户的登录凭据，供只读认证流程使用；不存在返回空。 */
    Optional<UserCredential> findCredentialById(long id);

    /** 加行锁查询用户登录凭据，供登录与禁用并发发生时复核最新状态（禁用或已删除用户仍返回最新记录）。 */
    Optional<UserCredential> lockCredentialById(long id);

    /**
     * 检查部门下是否存在未删除且启用的用户（会锁定命中的用户行）。
     * 供部门删除前置检查使用；调用方必须已锁定部门行。
     */
    boolean hasEnabledUserInDeptForUpdate(long deptId);
}

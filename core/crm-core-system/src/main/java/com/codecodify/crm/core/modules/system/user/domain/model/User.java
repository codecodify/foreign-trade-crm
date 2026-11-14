package com.codecodify.crm.core.modules.system.user.domain.model;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * 用户聚合根：维护账号资料、部门挂靠、个人工作时间与状态的业务规则；
 * 密码哈希以字符串持有，BCrypt 生成与校验由应用层完成。username 创建后不可修改。
 */
public final class User {

    /** 本次明确执行的业务变更，保持局部更新及同值赋值的调用意图。 */
    public enum Change {
        /** 显示名。 */
        NICKNAME,
        /** 所属部门。 */
        DEPT_ID,
        /** 工作邮箱。 */
        EMAIL,
        /** 手机号。 */
        MOBILE,
        /** 个人工作时间。 */
        WORK_TIME,
        /** 密码哈希。 */
        PASSWORD,
        /** 待改密标志。 */
        PASSWORD_CHANGE_REQUIRED,
        /** 状态。 */
        STATUS,
        /** 备注。 */
        REMARK
    }

    /** 新建对象在仓储插入、生成雪花 ID 之前尚无 ID。 */
    private final Long id;
    /** 登录账号，创建后不可修改。 */
    private final Username username;
    /** BCrypt 密码哈希。 */
    private String password;
    /** 显示名。 */
    private Nickname nickname;
    /** 所属部门 ID，null 表示未分配部门。 */
    private Long deptId;
    /** 工作邮箱，可为空。 */
    private String email;
    /** 手机号，可为空。 */
    private String mobile;
    /** 个人工作时间；跟随全局或个人覆盖。 */
    private WorkTime workTime;
    /** 是否强制改密。 */
    private boolean passwordChangeRequired;
    /** 账号状态。 */
    private UserStatus status;
    /** 备注，可为空。 */
    private String remark;
    /** 本次变更字段集合，供仓储按需更新。 */
    private final EnumSet<Change> changes = EnumSet.noneOf(Change.class);

    private User(Long id, Username username, String password, Nickname nickname, Long deptId,
                 String email, String mobile, WorkTime workTime, boolean passwordChangeRequired,
                 UserStatus status, String remark) {
        if (username == null || password == null || nickname == null || workTime == null || status == null) {
            throw new IllegalArgumentException("username、password、nickname、workTime 和 status 不能为空");
        }
        this.id = id;
        this.username = username;
        this.password = password;
        this.nickname = nickname;
        this.deptId = deptId;
        this.email = email;
        this.mobile = mobile;
        this.workTime = workTime;
        this.passwordChangeRequired = passwordChangeRequired;
        this.status = status;
        this.remark = remark;
    }

    /** 从数据库记录还原用户实体（不计入本次字段变更）。 */
    public static User restore(long id, String username, String password, String nickname, Long deptId,
                               String email, String mobile, LocalTimePair workTime, boolean passwordChangeRequired,
                               int status, String remark) {
        return new User(id, new Username(username), password, new Nickname(nickname), deptId,
                email, mobile, workTime.toWorkTime(), passwordChangeRequired,
                UserStatus.fromCode(status), remark);
    }

    /** 创建新用户；部门启用状态等跨域校验由应用层在写入前完成。 */
    public static User newInstance(String username, String password, String nickname, Long deptId,
                                   String email, String mobile, LocalTimePair workTime,
                                   boolean passwordChangeRequired, int status, String remark) {
        return new User(null, new Username(username), password, new Nickname(nickname), deptId,
                email, mobile, workTime.toWorkTime(), passwordChangeRequired,
                UserStatus.fromCode(status), remark);
    }

    /** 登录账号创建后不允许修改。 */
    public void assertUsernameUnchanged(String requestedUsername) {
        if (!username.value().equals(requestedUsername)) {
            throw new InvalidParameterException("username 创建后不允许修改");
        }
    }

    /** 修改显示名并记录变更。 */
    public void rename(Nickname nickname) {
        if (nickname == null) {
            throw new InvalidParameterException("nickname 不能为空");
        }
        this.nickname = nickname;
        changes.add(Change.NICKNAME);
    }

    /** 修改部门挂靠；null 表示显式清空为未分配，启用检查由应用端口提供。 */
    public void assignDept(Long deptId) {
        this.deptId = deptId;
        changes.add(Change.DEPT_ID);
    }

    /** 修改工作邮箱，允许清空。 */
    public void changeEmail(String email) {
        this.email = email;
        changes.add(Change.EMAIL);
    }

    /** 修改手机号，允许清空。 */
    public void changeMobile(String mobile) {
        this.mobile = mobile;
        changes.add(Change.MOBILE);
    }

    /** 修改个人工作时间；成对与先后规则由值对象保证。 */
    public void changeWorkTime(WorkTime workTime) {
        if (workTime == null) {
            throw new InvalidParameterException("workTime 不能为空");
        }
        this.workTime = workTime;
        changes.add(Change.WORK_TIME);
    }

    /** 修改密码并同步清除待改密标志；旧密码校验由应用层完成。 */
    public void changePassword(String passwordHash) {
        if (passwordHash == null || passwordHash.isBlank()) {
            throw new InvalidParameterException("password 不能为空");
        }
        this.password = passwordHash;
        this.passwordChangeRequired = false;
        changes.add(Change.PASSWORD);
        changes.add(Change.PASSWORD_CHANGE_REQUIRED);
    }

    /** 修改状态；禁用引发的会话吊销由应用层同事务完成。 */
    public void changeStatus(UserStatus status) {
        if (status == null) {
            throw new InvalidParameterException("status 只允许 0 或 1");
        }
        this.status = status;
        changes.add(Change.STATUS);
    }

    /** 修改备注，允许清空。 */
    public void changeRemark(String remark) {
        this.remark = remark;
        changes.add(Change.REMARK);
    }

    public long persistedId() {
        if (id == null) {
            throw new IllegalStateException("新建用户尚未持久化");
        }
        return id;
    }

    public Long id() { return id; }
    public Username username() { return username; }
    public String password() { return password; }
    public Nickname nickname() { return nickname; }
    public Long deptId() { return deptId; }
    public String email() { return email; }
    public String mobile() { return mobile; }
    public WorkTime workTime() { return workTime; }
    public boolean passwordChangeRequired() { return passwordChangeRequired; }
    public UserStatus status() { return status; }
    public String remark() { return remark; }
    /** 返回本次被修改的字段集合（只读）。 */
    public Set<Change> changes() {
        return changes.isEmpty() ? Set.of() : Collections.unmodifiableSet(EnumSet.copyOf(changes));
    }

    /**
     * 个人工作时间的原始起止对：两个 null 表示跟随全局，两个非 null 表示个人覆盖。
     * 成对与先后顺序校验统一由 {@link WorkTime} 处理。
     */
    public record LocalTimePair(java.time.LocalTime start, java.time.LocalTime end) {

        /** 转为工作时间值对象。 */
        public WorkTime toWorkTime() {
            return start == null && end == null ? WorkTime.FOLLOW_GLOBAL : new WorkTime(start, end);
        }
    }
}

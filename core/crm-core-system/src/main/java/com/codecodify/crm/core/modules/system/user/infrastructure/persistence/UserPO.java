package com.codecodify.crm.core.modules.system.user.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.codecodify.crm.core.modules.system.user.domain.model.User;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalTime;

/** 用户表持久化对象，对应 sys_user 表。 */
@Getter
@Setter
@TableName("sys_user")
public class UserPO {

    /** 主键，雪花 ID。 */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    /** 登录账号，创建后不允许修改。 */
    private String username;
    /** BCrypt 密码哈希。 */
    private String password;
    /** 显示名（真实姓名）。 */
    private String nickname;
    /** 所属部门 ID，null 表示未分配。 */
    private Long deptId;
    /** 工作邮箱。 */
    private String email;
    /** 手机号。 */
    private String mobile;
    /** 个人上班时间，null 表示跟随全局。 */
    private LocalTime workStartTime;
    /** 个人下班时间，null 表示跟随全局。 */
    private LocalTime workEndTime;
    /** 是否强制改密。 */
    private Boolean passwordChangeRequired;
    /** 状态，0 启用、1 禁用。 */
    private Integer status;
    /** 备注。 */
    private String remark;
    /** 创建人用户 ID。 */
    private Long creator;
    /** 创建时间（UTC）。 */
    private Instant createTime;
    /** 最后更新人用户 ID。 */
    private Long updater;
    /** 最后更新时间（UTC）。 */
    private Instant updateTime;
    /** 逻辑删除时间戳（UTC 毫秒），0 表示未删除。 */
    @TableLogic
    private Long deletedMillis = 0L;

    static UserPO fromNew(User user, long operator, Instant now) {
        var row = new UserPO();
        row.username = user.username().value();
        row.password = user.password();
        row.nickname = user.nickname().value();
        row.deptId = user.deptId();
        row.email = user.email();
        row.mobile = user.mobile();
        if (user.workTime().overridden()) {
            row.workStartTime = user.workTime().requireStart();
            row.workEndTime = user.workTime().requireEnd();
        }
        row.passwordChangeRequired = user.passwordChangeRequired();
        row.status = user.status().code();
        row.remark = user.remark();
        row.creator = operator;
        row.createTime = now;
        row.updater = operator;
        row.updateTime = now;
        return row;
    }
}

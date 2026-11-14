package com.codecodify.crm.core.modules.system.auth.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/** 登录日志持久化对象，对应 sys_login_log 表（只新增不删除）；message 仅记录标准原因码。 */
@Getter
@Setter
@TableName("sys_login_log")
public class LoginLogPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private String username;
    private Boolean success;
    private String ip;
    private String userAgent;
    private String message;
    private Instant createTime;
}

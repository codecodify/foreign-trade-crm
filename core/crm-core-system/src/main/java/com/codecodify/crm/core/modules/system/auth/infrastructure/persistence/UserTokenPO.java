package com.codecodify.crm.core.modules.system.auth.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.codecodify.crm.core.modules.system.auth.application.dto.TokenEntry;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/** 登录会话持久化对象，对应 sys_user_token 表；token 列保存 SHA-256 摘要。 */
@Getter
@Setter
@TableName("sys_user_token")
public class UserTokenPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long userId;
    private String token;
    private Instant expireTime;
    private Instant lastAccessTime;
    private String ip;
    private String userAgent;
    private Long creator;
    private Instant createTime;
    private Long updater;
    private Instant updateTime;
    @TableLogic
    private Long deletedMillis = 0L;

    static UserTokenPO fromEntry(TokenEntry entry, String tokenHash, long operator, Instant now) {
        var row = new UserTokenPO();
        row.userId = entry.userId();
        row.token = tokenHash;
        row.expireTime = entry.expireTime();
        row.lastAccessTime = entry.lastAccessTime();
        row.ip = entry.ip();
        row.userAgent = entry.userAgent();
        row.creator = operator;
        row.createTime = now;
        row.updater = operator;
        row.updateTime = now;
        return row;
    }
}

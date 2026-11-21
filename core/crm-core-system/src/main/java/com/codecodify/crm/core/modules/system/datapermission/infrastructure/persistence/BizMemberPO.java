package com.codecodify.crm.core.modules.system.datapermission.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/**
 * 业务记录协作成员实体 (sys_biz_member)。
 */
@Getter
@Setter
@TableName("sys_biz_member")
public class BizMemberPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String bizType;

    private Long bizId;

    private Long userId;

    private Integer permissionLevel;

    private Long creator;

    private Instant createTime;

    private Long updater;

    private Instant updateTime;

    @TableLogic
    private Long deletedMillis = 0L;
}

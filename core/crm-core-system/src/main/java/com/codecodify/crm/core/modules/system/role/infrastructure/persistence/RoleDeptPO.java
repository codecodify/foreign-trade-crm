package com.codecodify.crm.core.modules.system.role.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/** 角色自定义部门范围持久化对象，对应 sys_role_dept 表。 */
@Getter
@Setter
@TableName("sys_role_dept")
public class RoleDeptPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long roleId;
    private Long deptId;
    private Long creator;
    private Instant createTime;
    private Long updater;
    private Instant updateTime;
    @TableLogic
    private Long deletedMillis = 0L;

    public static RoleDeptPO of(long id, long roleId, long deptId, long operator, Instant now) {
        var row = new RoleDeptPO();
        row.id = id;
        row.roleId = roleId;
        row.deptId = deptId;
        row.creator = operator;
        row.createTime = now;
        row.updater = operator;
        row.updateTime = now;
        return row;
    }
}

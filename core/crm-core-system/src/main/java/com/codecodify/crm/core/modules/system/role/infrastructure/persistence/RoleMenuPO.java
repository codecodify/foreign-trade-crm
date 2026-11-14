package com.codecodify.crm.core.modules.system.role.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/** 角色菜单授权持久化对象，对应 sys_role_menu 表。 */
@Getter
@Setter
@TableName("sys_role_menu")
public class RoleMenuPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long roleId;
    private Long menuId;
    private Long creator;
    private Instant createTime;
    private Long updater;
    private Instant updateTime;
    @TableLogic
    private Long deletedMillis = 0L;

    static RoleMenuPO of(long id, long roleId, long menuId, long operator, Instant now) {
        var row = new RoleMenuPO();
        row.id = id;
        row.roleId = roleId;
        row.menuId = menuId;
        row.creator = operator;
        row.createTime = now;
        row.updater = operator;
        row.updateTime = now;
        return row;
    }
}

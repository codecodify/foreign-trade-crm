package com.codecodify.crm.core.modules.system.role.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/** 菜单（权限）持久化对象，对应 sys_menu 表；parent_id 为浅树关系。 */
@Getter
@Setter
@TableName("sys_menu")
public class MenuPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long parentId;
    private String name;
    private Integer type;
    private String perms;
    private String path;
    private String icon;
    private Integer sort;
    private Integer status;
    private Long creator;
    private Instant createTime;
    private Long updater;
    private Instant updateTime;
    @TableLogic
    private Long deletedMillis = 0L;
}

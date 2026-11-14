package com.codecodify.crm.core.modules.system.role.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/** 角色持久化对象，对应 sys_role 表。 */
@Getter
@Setter
@TableName("sys_role")
public class RolePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private String code;
    private String name;
    private Integer dataScope;
    private Integer sort;
    private Integer status;
    private String remark;
    private Long creator;
    private Instant createTime;
    private Long updater;
    private Instant updateTime;
    @TableLogic
    private Long deletedMillis = 0L;

    static RolePO ofNew(String code, String name, int dataScope, int sort, int status, String remark,
                        long operator, Instant now) {
        var row = new RolePO();
        row.code = code;
        row.name = name;
        row.dataScope = dataScope;
        row.sort = sort;
        row.status = status;
        row.remark = remark;
        row.creator = operator;
        row.createTime = now;
        row.updater = operator;
        row.updateTime = now;
        return row;
    }
}

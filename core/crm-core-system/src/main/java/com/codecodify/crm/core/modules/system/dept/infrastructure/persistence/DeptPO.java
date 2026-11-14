package com.codecodify.crm.core.modules.system.dept.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.codecodify.crm.core.modules.system.dept.domain.model.Dept;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/** 部门表持久化对象，对应 sys_dept 表。 */
@Getter
@Setter
@TableName("sys_dept")
public class DeptPO {

    /** 主键，雪花 ID。 */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    /** 父部门 ID，根部门为 0。 */
    private Long parentId;
    /** 祖先路径，逗号分隔，如 "0,100"。 */
    private String ancestors;
    /** 部门名称。 */
    private String name;
    /** 负责人用户 ID，可为空。 */
    private Long leaderUserId;
    /** 排序值，升序。 */
    private Integer sort;
    /** 状态，仅允许 0 或 1。 */
    private Integer status;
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

    static DeptPO fromNew(Dept dept, long operator, Instant now) {
        var row = new DeptPO();
        row.parentId = dept.parentId();
        row.ancestors = dept.ancestors();
        row.name = dept.name().value();
        row.leaderUserId = dept.leaderUserId();
        row.sort = dept.sort();
        row.status = dept.status().code();
        row.creator = operator;
        row.createTime = now;
        row.updater = operator;
        row.updateTime = now;
        return row;
    }
}

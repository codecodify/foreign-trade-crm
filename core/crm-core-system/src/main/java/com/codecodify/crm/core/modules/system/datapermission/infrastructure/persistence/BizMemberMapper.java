package com.codecodify.crm.core.modules.system.datapermission.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.codecodify.crm.core.modules.system.datapermission.application.dto.BizMemberItem;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.Instant;
import java.util.List;

/** 业务协作成员数据访问接口（sys_biz_member）。 */
@Mapper
public interface BizMemberMapper extends BaseMapper<BizMemberPO> {

    @Select("""
            SELECT user_id AS userId, permission_level AS permissionLevel
            FROM sys_biz_member
            WHERE biz_type = #{bizType} AND biz_id = #{bizId} AND deleted_millis = 0
            ORDER BY id
            """)
    List<BizMemberItem> selectActiveMembers(@Param("bizType") String bizType, @Param("bizId") long bizId);

    @Select("""
            SELECT permission_level
            FROM sys_biz_member
            WHERE biz_type = #{bizType} AND biz_id = #{bizId} AND user_id = #{userId} AND deleted_millis = 0
            LIMIT 1
            """)
    Integer selectActivePermissionLevel(@Param("bizType") String bizType, @Param("bizId") long bizId,
                                        @Param("userId") long userId);

    @Select("""
            SELECT id, biz_type AS bizType, biz_id AS bizId, user_id AS userId,
                   permission_level AS permissionLevel, creator, create_time AS createTime,
                   updater, update_time AS updateTime, deleted_millis AS deletedMillis
            FROM sys_biz_member
            WHERE biz_type = #{bizType} AND biz_id = #{bizId} AND user_id = #{userId} AND deleted_millis = 0
            LIMIT 1 FOR UPDATE
            """)
    BizMemberPO selectActiveForUpdate(@Param("bizType") String bizType, @Param("bizId") long bizId,
                                      @Param("userId") long userId);

    @Update("""
            UPDATE sys_biz_member
            SET deleted_millis = id, updater = #{operator}, update_time = #{updateTime}
            WHERE biz_type = #{bizType} AND biz_id = #{bizId} AND user_id = #{userId} AND deleted_millis = 0
            """)
    int logicalDelete(@Param("bizType") String bizType, @Param("bizId") long bizId, @Param("userId") long userId,
                      @Param("operator") Long operator, @Param("updateTime") Instant updateTime);
}

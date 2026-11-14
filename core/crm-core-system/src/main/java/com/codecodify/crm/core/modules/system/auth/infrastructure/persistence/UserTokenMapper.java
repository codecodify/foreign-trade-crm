package com.codecodify.crm.core.modules.system.auth.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.codecodify.crm.core.modules.system.auth.application.dto.StoredToken;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

/**
 * 登录会话数据访问。token 列保存 SHA-256 摘要并区分大小写；
 * 认证查询保持无锁读取，吊销使用逻辑删除，续期通过条件更新保证不恢复已删除记录。
 */
@Mapper
public interface UserTokenMapper extends BaseMapper<UserTokenPO> {

    /** 按令牌摘要无锁查询有效会话（未删除且未过期）。 */
    @Select("""
            SELECT id, user_id, expire_time, last_access_time
            FROM sys_user_token
            WHERE token = #{tokenHash} AND deleted_millis = 0 AND expire_time > #{now}
            """)
    StoredToken selectValidByToken(@Param("tokenHash") String tokenHash, @Param("now") Instant now);

    /** 滑动续期：仅当仍未删除且未过期时更新过期与访问时刻，返回影响行数。 */
    @Update("""
            UPDATE sys_user_token
            SET expire_time = #{newExpireTime}, last_access_time = #{accessTime},
                updater = #{operator}, update_time = #{updateTime}
            WHERE id = #{id} AND deleted_millis = 0 AND expire_time > #{validBefore}
            """)
    int renewIfValid(@Param("id") long id, @Param("newExpireTime") Instant newExpireTime,
                     @Param("accessTime") Instant accessTime, @Param("operator") long operator,
                     @Param("updateTime") Instant updateTime, @Param("validBefore") Instant validBefore);

    /** 逻辑吊销单个会话（按令牌摘要）并写审计，返回影响行数。 */
    @Update("""
            UPDATE sys_user_token
            SET deleted_millis = #{deletedMillis}, updater = #{operator}, update_time = #{updateTime}
            WHERE token = #{tokenHash} AND deleted_millis = 0
            """)
    int logicalDeleteByToken(@Param("tokenHash") String tokenHash, @Param("operator") long operator,
                             @Param("updateTime") Instant updateTime, @Param("deletedMillis") long deletedMillis);

    /** 逻辑吊销用户全部会话并写审计，返回影响行数。 */
    @Update("""
            UPDATE sys_user_token
            SET deleted_millis = #{deletedMillis}, updater = #{operator}, update_time = #{updateTime}
            WHERE user_id = #{userId} AND deleted_millis = 0
            """)
    int logicalDeleteByUser(@Param("userId") long userId, @Param("operator") long operator,
                            @Param("updateTime") Instant updateTime, @Param("deletedMillis") long deletedMillis);

    /** 用户是否存在未删除、未过期会话。 */
    @Select("""
            SELECT id FROM sys_user_token
            WHERE user_id = #{userId} AND deleted_millis = 0 AND expire_time > #{now} LIMIT 1
            """)
    Long selectActiveId(@Param("userId") long userId, @Param("now") Instant now);

    /** 删除用户前加行锁实时检查是否存在有效会话，避免受外层 REPEATABLE READ 事务旧视图影响。 */
    @Select("""
            SELECT id FROM sys_user_token
            WHERE user_id = #{userId} AND deleted_millis = 0 AND expire_time > #{now}
            LIMIT 1 FOR UPDATE
            """)
    Long selectActiveIdForUpdate(@Param("userId") long userId, @Param("now") Instant now);

    /** 给定 ID 中存在未删除、未过期会话的用户 ID 子集。 */
    @Select("""
            <script>
            SELECT DISTINCT user_id FROM sys_user_token
            WHERE deleted_millis = 0 AND expire_time > #{now} AND user_id IN
            <foreach collection="userIds" item="userId" open="(" separator="," close=")">#{userId}</foreach>
            </script>
            """)
    List<Long> selectOnlineUserIds(@Param("userIds") Collection<Long> userIds, @Param("now") Instant now);
}

package com.codecodify.crm.core.modules.customer.profile.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

/**
 * 客户表数据访问接口，负责 crm_customer 的查询、行锁读取与逻辑删除。
 */
@Mapper
public interface CustomerMapper extends BaseMapper<CustomerPO> {

    /** 按主键加行锁读取未删除客户，不存在时返回 null。 */
    @Select("""
            SELECT *
            FROM crm_customer
            WHERE id = #{id} AND deleted_millis = 0
            FOR UPDATE
            """)
    CustomerPO selectByIdForUpdate(@Param("id") long id);

    /** 按主键无锁读取未删除客户，供详情查询（随后由应用层执行 DataPermissionApi 校验）及跨模块 API 使用。 */
    @Select("""
            SELECT *
            FROM crm_customer
            WHERE id = #{id} AND deleted_millis = 0
            """)
    CustomerPO selectRawById(@Param("id") long id);

    /** 按主键集合批量读取未删除客户，按 ID 升序。 */
    @Select("""
            <script>
            SELECT *
            FROM crm_customer
            WHERE deleted_millis = 0 AND id IN
            <foreach collection="ids" item="id" open="(" separator="," close=")">#{id}</foreach>
            ORDER BY id
            </script>
            """)
    List<CustomerPO> selectRawByIds(@Param("ids") Collection<Long> ids);

    /** 供系统内部 API 回写成交状态、等级与跟进时间（调用方已在同事务内锁定该客户行）。 */
    @Update("""
            UPDATE crm_customer
            SET level = #{level},
                deal_status = #{dealStatus},
                contact_last_time = #{contactLastTime},
                contact_next_time = #{contactNextTime},
                updater = #{operator},
                update_time = #{updateTime}
            WHERE id = #{id} AND deleted_millis = 0
            """)
    int updateSystemStateById(@Param("id") long id,
                              @Param("level") String level,
                              @Param("dealStatus") boolean dealStatus,
                              @Param("contactLastTime") Instant contactLastTime,
                              @Param("contactNextTime") Instant contactNextTime,
                              @Param("operator") long operator,
                              @Param("updateTime") Instant updateTime);

    /** 逻辑删除客户并写入删除审计字段，返回影响行数。 */
    @Update("""
            UPDATE crm_customer
            SET deleted_millis = #{deletedMillis}, updater = #{operator}, update_time = #{updateTime}
            WHERE id = #{id} AND deleted_millis = 0
            """)
    int logicalDeleteWithAudit(@Param("id") long id,
                               @Param("operator") long operator,
                               @Param("updateTime") Instant updateTime,
                               @Param("deletedMillis") long deletedMillis);

    /** 公海领取/分配条件更新：仅当 owner_user_id IS NULL 时更新成功，防止并发抢单。 */
    @Update("""
            UPDATE crm_customer
            SET owner_user_id = #{ownerUserId},
                dept_id = #{deptId},
                owner_time = #{ownerTime},
                lock_status = 0,
                updater = #{operator},
                update_time = #{updateTime}
            WHERE id = #{id}
              AND owner_user_id IS NULL
              AND deleted_millis = 0
            """)
    int claimFromPoolConditionally(@Param("id") long id,
                                   @Param("ownerUserId") long ownerUserId,
                                   @Param("deptId") Long deptId,
                                   @Param("ownerTime") Instant ownerTime,
                                   @Param("operator") long operator,
                                   @Param("updateTime") Instant updateTime);

    /** 将客户退回或自动回收到公海（调用方已持有该客户行锁）。 */
    @Update("""
            UPDATE crm_customer
            SET owner_user_id = NULL,
                dept_id = NULL,
                owner_time = NULL,
                pre_owner_user_id = #{preOwnerUserId},
                pool_entered_time = #{poolEnteredTime},
                pool_reason = #{poolReason},
                lock_status = 0,
                updater = #{operator},
                update_time = #{updateTime}
            WHERE id = #{id} AND deleted_millis = 0
            """)
    int putBackToPoolById(@Param("id") long id,
                          @Param("preOwnerUserId") Long preOwnerUserId,
                          @Param("poolEnteredTime") Instant poolEnteredTime,
                          @Param("poolReason") String poolReason,
                          @Param("operator") long operator,
                          @Param("updateTime") Instant updateTime);

    /** 更新私海客户锁定状态（调用方已持有该客户行锁）。 */
    @Update("""
            UPDATE crm_customer
            SET lock_status = #{lockStatus},
                updater = #{operator},
                update_time = #{updateTime}
            WHERE id = #{id} AND deleted_millis = 0
            """)
    int updateLockStatusById(@Param("id") long id,
                             @Param("lockStatus") boolean lockStatus,
                             @Param("operator") long operator,
                             @Param("updateTime") Instant updateTime);

    /** 统计指定负责人名下未删除私海客户数（includeDealt 为 false 时仅统计 deal_status = 0）。 */
    @Select("""
            <script>
            SELECT COUNT(*)
            FROM crm_customer
            WHERE owner_user_id = #{ownerUserId}
              AND deleted_millis = 0
              <if test="!includeDealt">
                AND deal_status = 0
              </if>
            </script>
            """)
    long countActivePrivateByOwner(@Param("ownerUserId") long ownerUserId,
                                   @Param("includeDealt") boolean includeDealt);

    /** 统计指定负责人名下已锁定的未删除私海客户数。 */
    @Select("""
            SELECT COUNT(*)
            FROM crm_customer
            WHERE owner_user_id = #{ownerUserId}
              AND lock_status = 1
              AND deleted_millis = 0
            """)
    long countActiveLockedByOwner(@Param("ownerUserId") long ownerUserId);

    /** 统计符合筛选条件的公海客户总数（仅 owner_user_id IS NULL）。 */
    @Select("""
            <script>
            SELECT COUNT(*)
            FROM crm_customer
            WHERE owner_user_id IS NULL
              AND deleted_millis = 0
              <if test="level != null">
                AND level = #{level}
              </if>
              <if test="stage != null">
                AND stage = #{stage}
              </if>
              <if test="countryCode != null">
                AND country_code = #{countryCode}
              </if>
              <if test="source != null">
                AND source = #{source}
              </if>
              <if test="likePattern != null">
                AND (name LIKE #{likePattern} ESCAPE '\\\\' OR domain LIKE #{likePattern} ESCAPE '\\\\')
              </if>
            </script>
            """)
    long countPoolCustomers(@Param("level") String level,
                            @Param("stage") String stage,
                            @Param("countryCode") String countryCode,
                            @Param("source") String source,
                            @Param("likePattern") String likePattern);

    /** 分页查询公海客户列表（仅 owner_user_id IS NULL）。 */
    @Select("""
            <script>
            SELECT *
            FROM crm_customer
            WHERE owner_user_id IS NULL
              AND deleted_millis = 0
              <if test="level != null">
                AND level = #{level}
              </if>
              <if test="stage != null">
                AND stage = #{stage}
              </if>
              <if test="countryCode != null">
                AND country_code = #{countryCode}
              </if>
              <if test="source != null">
                AND source = #{source}
              </if>
              <if test="likePattern != null">
                AND (name LIKE #{likePattern} ESCAPE '\\\\' OR domain LIKE #{likePattern} ESCAPE '\\\\')
              </if>
            ORDER BY id ASC
            LIMIT #{offset}, #{limit}
            </script>
            """)
    List<CustomerPO> selectPoolCustomers(@Param("level") String level,
                                         @Param("stage") String stage,
                                         @Param("countryCode") String countryCode,
                                         @Param("source") String source,
                                         @Param("likePattern") String likePattern,
                                         @Param("offset") int offset,
                                         @Param("limit") int limit);

    /** 跨全公司扫描未成交且未锁定的私海客户候选列表（供后台自动回收任务使用）。 */
    @Select("""
            SELECT *
            FROM crm_customer
            WHERE owner_user_id IS NOT NULL
              AND deal_status = 0
              AND lock_status = 0
              AND deleted_millis = 0
            ORDER BY id ASC
            LIMIT #{maxCandidates}
            """)
    List<CustomerPO> selectRecycleCandidates(@Param("maxCandidates") int maxCandidates);

    /** 查询指定负责人名下全部未删除私海客户（供提醒中心统计本人名下待联系与未跟进客户）。 */
    @Select("""
            SELECT *
            FROM crm_customer
            WHERE owner_user_id = #{ownerUserId}
              AND deleted_millis = 0
            ORDER BY id ASC
            """)
    List<CustomerPO> selectActivePrivateByOwner(@Param("ownerUserId") long ownerUserId);

    /** 私海客户转移负责人并自动解除锁定（调用方已持有该客户行锁）。 */
    @Update("""
            UPDATE crm_customer
            SET owner_user_id = #{ownerUserId},
                dept_id = #{deptId},
                owner_time = #{ownerTime},
                pre_owner_user_id = #{preOwnerUserId},
                lock_status = 0,
                updater = #{operator},
                update_time = #{updateTime}
            WHERE id = #{id} AND deleted_millis = 0
            """)
    int transferOwnerById(@Param("id") long id,
                          @Param("ownerUserId") long ownerUserId,
                          @Param("deptId") Long deptId,
                          @Param("ownerTime") Instant ownerTime,
                          @Param("preOwnerUserId") Long preOwnerUserId,
                          @Param("operator") long operator,
                          @Param("updateTime") Instant updateTime);

    /** 更新合并后保留主客户的补齐字段、标签、等级与成交状态（调用方已持有主从客户行锁）。 */
    @Update("""
            UPDATE crm_customer
            SET website = #{website},
                domain = #{domain},
                country_code = #{countryCode},
                level = #{level},
                source = #{source},
                tags = #{tags},
                deal_status = #{dealStatus},
                contact_last_time = #{contactLastTime},
                remark = #{remark},
                updater = #{operator},
                update_time = #{updateTime}
            WHERE id = #{id} AND deleted_millis = 0
            """)
    int updateMergedTargetById(@Param("id") long id,
                               @Param("website") String website,
                               @Param("domain") String domain,
                               @Param("countryCode") String countryCode,
                               @Param("level") String level,
                               @Param("source") String source,
                               @Param("tags") String tags,
                               @Param("dealStatus") boolean dealStatus,
                               @Param("contactLastTime") Instant contactLastTime,
                               @Param("remark") String remark,
                               @Param("operator") long operator,
                               @Param("updateTime") Instant updateTime);

    /**
     * 供看板统计：统计指定时间区间内新建的客户数。本语句与下面两条统计语句都不登记数据权限豁免，
     * 数据权限拦截器会按当前登录用户的范围追加行级条件。
     */
    @Select("""
            SELECT COUNT(*)
            FROM crm_customer
            WHERE deleted_millis = 0
              AND create_time >= #{startTime}
              AND create_time < #{endTime}
            """)
    long selectNewCustomerCount(@Param("startTime") Instant startTime, @Param("endTime") Instant endTime);

    /** 供看板统计：指定时刻之前创建的客户按等级计数。 */
    @Select("""
            SELECT level AS level, COUNT(*) AS itemCount
            FROM crm_customer
            WHERE deleted_millis = 0
              AND create_time < #{asOfTime}
            GROUP BY level
            ORDER BY level ASC
            """)
    List<LevelCountRow> selectLevelCountRows(@Param("asOfTime") Instant asOfTime);

    /** 供看板统计：指定时间区间内新建的客户按负责人计数并降序排列。 */
    @Select("""
            SELECT owner_user_id AS ownerUserId, COUNT(*) AS itemCount
            FROM crm_customer
            WHERE deleted_millis = 0
              AND create_time >= #{startTime}
              AND create_time < #{endTime}
            GROUP BY owner_user_id
            ORDER BY itemCount DESC, ownerUserId ASC
            LIMIT #{limit}
            """)
    List<OwnerCountRow> selectNewCustomerRankingRows(@Param("startTime") Instant startTime,
                                                     @Param("endTime") Instant endTime,
                                                     @Param("limit") int limit);

    /** 供看板统计：指定时刻之前创建的客户按国家或地区计数。 */
    @Select("""
            SELECT country_code AS label, COUNT(*) AS itemCount
            FROM crm_customer
            WHERE deleted_millis = 0
              AND create_time < #{asOfTime}
            GROUP BY country_code
            ORDER BY itemCount DESC, label ASC
            """)
    List<LabelCountRow> selectCountryCountRows(@Param("asOfTime") Instant asOfTime);

    /** 供看板统计：指定时刻之前创建的客户按客户来源计数。 */
    @Select("""
            SELECT source AS label, COUNT(*) AS itemCount
            FROM crm_customer
            WHERE deleted_millis = 0
              AND create_time < #{asOfTime}
            GROUP BY source
            ORDER BY itemCount DESC, label ASC
            """)
    List<LabelCountRow> selectSourceCountRows(@Param("asOfTime") Instant asOfTime);

    /** 看板客户按等级计数统计行。 */
    record LevelCountRow(String level, long itemCount) {
    }

    /** 看板客户按国家、来源等分组计数统计行（label 为空表示客户未填写该项）。 */
    record LabelCountRow(String label, long itemCount) {
    }

    /** 看板客户按负责人计数统计行（负责人为空表示客户当前在公海）。 */
    record OwnerCountRow(Long ownerUserId, long itemCount) {
    }
}

package com.codecodify.crm.core.modules.quotation.quote.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * 外贸报价单主表（{@code crm_quotation}）MyBatis-Plus Mapper。
 */
@Mapper
public interface QuotationMapper extends BaseMapper<QuotationPO> {

    /** 按主键读取未删除的外贸报价单（由应用层执行读权限校验）。 */
    @Select("""
            SELECT *
            FROM crm_quotation
            WHERE id = #{id} AND deleted_millis = 0
            """)
    QuotationPO selectRawById(@Param("id") long id);

    /** 按主键加行锁读取未删除的外贸报价单。 */
    @Select("""
            SELECT *
            FROM crm_quotation
            WHERE id = #{id} AND deleted_millis = 0
            FOR UPDATE
            """)
    QuotationPO selectByIdForUpdate(@Param("id") long id);

    /** 加锁查询指定客户名下是否存在未删除的报价单（供删除客户前的关联检查使用）。 */
    @Select("""
            SELECT id
            FROM crm_quotation
            WHERE customer_id = #{customerId} AND deleted_millis = 0
            ORDER BY id ASC
            LIMIT 1
            FOR UPDATE
            """)
    Long selectActiveIdByCustomerIdForUpdate(@Param("customerId") long customerId);

    /** 加锁查询指定商机是否仍被未删除的报价单引用（供删除商机前的关联检查使用）。 */
    @Select("""
            SELECT id
            FROM crm_quotation
            WHERE opportunity_id = #{opportunityId} AND deleted_millis = 0
            ORDER BY id ASC
            LIMIT 1
            FOR UPDATE
            """)
    Long selectActiveIdByOpportunityIdForUpdate(@Param("opportunityId") long opportunityId);

    /** 客户转移事务内级联移交该客户名下原负责人的报价单。 */
    @Update("""
            <script>
            UPDATE crm_quotation
            SET owner_user_id = #{toUserId},
                dept_id = #{toDeptId},
                updater = #{operator},
                update_time = #{updateTime}
            WHERE customer_id = #{customerId}
              AND deleted_millis = 0
              <if test="fromUserId != null">
              AND owner_user_id = #{fromUserId}
              </if>
            </script>
            """)
    int transferByCustomer(@Param("customerId") long customerId,
                           @Param("fromUserId") Long fromUserId,
                           @Param("toUserId") long toUserId,
                           @Param("toDeptId") Long toDeptId,
                           @Param("operator") long operator,
                           @Param("updateTime") Instant updateTime);

    /** 重复客户合并事务内将被合并源客户名下的报价单归并到保留主客户名下。 */
    @Update("""
            <script>
            UPDATE crm_quotation
            SET customer_id = #{targetCustomerId},
                <if test="targetOwnerUserId != null">
                owner_user_id = #{targetOwnerUserId},
                dept_id = #{targetDeptId},
                </if>
                updater = #{operator},
                update_time = #{updateTime}
            WHERE customer_id = #{sourceCustomerId}
              AND deleted_millis = 0
            </script>
            """)
    int rebindCustomerQuotations(@Param("sourceCustomerId") long sourceCustomerId,
                                 @Param("targetCustomerId") long targetCustomerId,
                                 @Param("targetOwnerUserId") Long targetOwnerUserId,
                                 @Param("targetDeptId") Long targetDeptId,
                                 @Param("operator") long operator,
                                 @Param("updateTime") Instant updateTime);

    /** 统计指定负责人名下处于已批准（2）或已发送（4）且有效期在预警截止日期之前的报价单条数。 */
    @Select("""
            SELECT COUNT(*)
            FROM crm_quotation
            WHERE owner_user_id = #{ownerUserId}
              AND deleted_millis = 0
              AND status IN (2, 4)
              AND valid_until <= #{thresholdDate}
            """)
    long countExpiringByOwner(@Param("ownerUserId") long ownerUserId,
                              @Param("thresholdDate") LocalDate thresholdDate);

    /** 分页查询指定负责人名下处于已批准（2）或已发送（4）且有效期在预警截止日期之前的报价单列表。 */
    @Select("""
            SELECT *
            FROM crm_quotation
            WHERE owner_user_id = #{ownerUserId}
              AND deleted_millis = 0
              AND status IN (2, 4)
              AND valid_until <= #{thresholdDate}
            ORDER BY valid_until ASC, id ASC
            LIMIT #{limit} OFFSET #{offset}
            """)
    List<QuotationPO> selectExpiringByOwner(@Param("ownerUserId") long ownerUserId,
                                            @Param("thresholdDate") LocalDate thresholdDate,
                                            @Param("offset") int offset,
                                            @Param("limit") int limit);

    /** 逻辑删除报价单并写入删除审计字段。 */
    @Update("""
            UPDATE crm_quotation
            SET deleted_millis = #{deletedMillis},
                updater = #{operator},
                update_time = #{updateTime}
            WHERE id = #{id} AND deleted_millis = 0
            """)
    int logicalDeleteWithAudit(@Param("id") long id,
                               @Param("operator") long operator,
                               @Param("updateTime") Instant updateTime,
                               @Param("deletedMillis") long deletedMillis);
}

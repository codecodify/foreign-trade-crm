package com.codecodify.crm.core.modules.customer.dedup.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

/**
 * 客户建档黑名单与全公司跨权限查重数据访问接口。
 * 查重专用查询方法在 DataPermissionQueryConfiguration 中显式登记，仅返回查重摘要所需字段。
 */
@Mapper
public interface CustomerBlacklistMapper extends BaseMapper<CustomerBlacklistPO> {

    /** 按主键加行锁读取未删除的黑名单条目。 */
    @Select("""
            SELECT *
            FROM crm_customer_blacklist
            WHERE id = #{id} AND deleted_millis = 0
            FOR UPDATE
            """)
    CustomerBlacklistPO selectByIdForUpdate(@Param("id") long id);

    /** 查询指定匹配类型与规范化值是否已存在未删除的黑名单记录。 */
    @Select("""
            SELECT id
            FROM crm_customer_blacklist
            WHERE match_type = #{matchType} AND normalized_value = #{normalizedValue} AND deleted_millis = 0
            LIMIT 1
            """)
    Long selectActiveIdByTypeAndValue(@Param("matchType") int matchType,
                                      @Param("normalizedValue") String normalizedValue);

    /** 查询命中邮箱、企业域名集合或规范化公司名的启用状态黑名单条目。 */
    @Select("""
            <script>
            SELECT *
            FROM crm_customer_blacklist
            WHERE status = 0 AND deleted_millis = 0
              AND (
                1 = 0
                <if test="normalizedEmail != null">
                  OR (match_type = 1 AND normalized_value = #{normalizedEmail})
                </if>
                <if test="enterpriseDomains != null and !enterpriseDomains.isEmpty()">
                  OR (match_type = 2 AND normalized_value IN
                  <foreach collection="enterpriseDomains" item="d" open="(" separator="," close=")">#{d}</foreach>)
                </if>
                <if test="normalizedCompanyName != null">
                  OR (match_type = 3 AND normalized_value = #{normalizedCompanyName})
                </if>
              )
            ORDER BY id ASC
            </script>
            """)
    List<CustomerBlacklistPO> selectEnabledMatches(
            @Param("normalizedEmail") String normalizedEmail,
            @Param("enterpriseDomains") Collection<String> enterpriseDomains,
            @Param("normalizedCompanyName") String normalizedCompanyName);

    /** 逻辑删除黑名单条目并写入删除审计。 */
    @Update("""
            UPDATE crm_customer_blacklist
            SET deleted_millis = #{deletedMillis}, updater = #{operator}, update_time = #{updateTime}
            WHERE id = #{id} AND deleted_millis = 0
            """)
    int logicalDeleteWithAudit(@Param("id") long id,
                               @Param("operator") long operator,
                               @Param("updateTime") Instant updateTime,
                               @Param("deletedMillis") long deletedMillis);

    /** 跨全公司按规范化公司名或企业域名精确查询未删除客户（只读摘要）。 */
    @Select("""
            <script>
            SELECT id AS customerId, name AS customerName, owner_user_id AS ownerUserId,
                   dept_id AS deptId, normalized_name AS normalizedName, domain
            FROM crm_customer
            WHERE deleted_millis = 0
              <if test="excludeCustomerId != null">
                AND id &lt;&gt; #{excludeCustomerId}
              </if>
              AND (
                1 = 0
                <if test="normalizedCompanyName != null">
                  OR normalized_name = #{normalizedCompanyName}
                </if>
                <if test="enterpriseDomains != null and !enterpriseDomains.isEmpty()">
                  OR domain IN
                  <foreach collection="enterpriseDomains" item="d" open="(" separator="," close=")">#{d}</foreach>
                </if>
              )
            ORDER BY id ASC
            LIMIT 50
            </script>
            """)
    List<CustomerExactCandidateRow> selectCustomerExactMatches(
            @Param("normalizedCompanyName") String normalizedCompanyName,
            @Param("enterpriseDomains") Collection<String> enterpriseDomains,
            @Param("excludeCustomerId") Long excludeCustomerId);

    /** 写事务内加锁跨全公司按规范化公司名或企业域名精确查询未删除客户（防止并发建档撞单）。 */
    @Select("""
            <script>
            SELECT id AS customerId, name AS customerName, owner_user_id AS ownerUserId,
                   dept_id AS deptId, normalized_name AS normalizedName, domain
            FROM crm_customer
            WHERE deleted_millis = 0
              <if test="excludeCustomerId != null">
                AND id &lt;&gt; #{excludeCustomerId}
              </if>
              AND (
                1 = 0
                <if test="normalizedCompanyName != null">
                  OR normalized_name = #{normalizedCompanyName}
                </if>
                <if test="enterpriseDomains != null and !enterpriseDomains.isEmpty()">
                  OR domain IN
                  <foreach collection="enterpriseDomains" item="d" open="(" separator="," close=")">#{d}</foreach>
                </if>
              )
            ORDER BY id ASC
            LIMIT 50
            FOR UPDATE
            </script>
            """)
    List<CustomerExactCandidateRow> selectCustomerExactMatchesForUpdate(
            @Param("normalizedCompanyName") String normalizedCompanyName,
            @Param("enterpriseDomains") Collection<String> enterpriseDomains,
            @Param("excludeCustomerId") Long excludeCustomerId);

    /** 跨全公司按企业邮箱域名、完整邮箱、规范化电话或 WhatsApp 精确查询未删除联系人及所属客户摘要。 */
    @Select("""
            <script>
            SELECT cu.id AS customerId, cu.name AS customerName, cu.owner_user_id AS ownerUserId,
                   cu.dept_id AS deptId, ct.email, ct.normalized_email AS normalizedEmail,
                   ct.email_domain AS emailDomain, ct.mobile, ct.normalized_mobile AS normalizedMobile,
                   ct.whatsapp, ct.normalized_whatsapp AS normalizedWhatsapp
            FROM crm_contact ct
            JOIN crm_customer cu ON cu.id = ct.customer_id AND cu.deleted_millis = 0
            WHERE ct.deleted_millis = 0
              <if test="excludeCustomerId != null">
                AND cu.id &lt;&gt; #{excludeCustomerId}
              </if>
              <if test="excludeContactId != null">
                AND ct.id &lt;&gt; #{excludeContactId}
              </if>
              AND (
                1 = 0
                <if test="enterpriseDomains != null and !enterpriseDomains.isEmpty()">
                  OR ct.email_domain IN
                  <foreach collection="enterpriseDomains" item="d" open="(" separator="," close=")">#{d}</foreach>
                </if>
                <if test="normalizedEmail != null">
                  OR ct.normalized_email = #{normalizedEmail}
                </if>
                <if test="normalizedPhones != null and !normalizedPhones.isEmpty()">
                  OR ct.normalized_mobile IN
                  <foreach collection="normalizedPhones" item="p" open="(" separator="," close=")">#{p}</foreach>
                  OR ct.normalized_whatsapp IN
                  <foreach collection="normalizedPhones" item="p" open="(" separator="," close=")">#{p}</foreach>
                </if>
              )
            ORDER BY cu.id ASC, ct.id ASC
            LIMIT 50
            </script>
            """)
    List<ContactExactCandidateRow> selectContactExactMatches(
            @Param("enterpriseDomains") Collection<String> enterpriseDomains,
            @Param("normalizedEmail") String normalizedEmail,
            @Param("normalizedPhones") Collection<String> normalizedPhones,
            @Param("excludeCustomerId") Long excludeCustomerId,
            @Param("excludeContactId") Long excludeContactId);

    /** 写事务内加锁跨全公司按企业邮箱域名、完整邮箱、规范化电话或 WhatsApp 精确查询未删除联系人。 */
    @Select("""
            <script>
            SELECT cu.id AS customerId, cu.name AS customerName, cu.owner_user_id AS ownerUserId,
                   cu.dept_id AS deptId, ct.email, ct.normalized_email AS normalizedEmail,
                   ct.email_domain AS emailDomain, ct.mobile, ct.normalized_mobile AS normalizedMobile,
                   ct.whatsapp, ct.normalized_whatsapp AS normalizedWhatsapp
            FROM crm_contact ct
            JOIN crm_customer cu ON cu.id = ct.customer_id AND cu.deleted_millis = 0
            WHERE ct.deleted_millis = 0
              <if test="excludeCustomerId != null">
                AND cu.id &lt;&gt; #{excludeCustomerId}
              </if>
              <if test="excludeContactId != null">
                AND ct.id &lt;&gt; #{excludeContactId}
              </if>
              AND (
                1 = 0
                <if test="enterpriseDomains != null and !enterpriseDomains.isEmpty()">
                  OR ct.email_domain IN
                  <foreach collection="enterpriseDomains" item="d" open="(" separator="," close=")">#{d}</foreach>
                </if>
                <if test="normalizedEmail != null">
                  OR ct.normalized_email = #{normalizedEmail}
                </if>
                <if test="normalizedPhones != null and !normalizedPhones.isEmpty()">
                  OR ct.normalized_mobile IN
                  <foreach collection="normalizedPhones" item="p" open="(" separator="," close=")">#{p}</foreach>
                  OR ct.normalized_whatsapp IN
                  <foreach collection="normalizedPhones" item="p" open="(" separator="," close=")">#{p}</foreach>
                </if>
              )
            ORDER BY cu.id ASC, ct.id ASC
            LIMIT 50
            FOR UPDATE
            </script>
            """)
    List<ContactExactCandidateRow> selectContactExactMatchesForUpdate(
            @Param("enterpriseDomains") Collection<String> enterpriseDomains,
            @Param("normalizedEmail") String normalizedEmail,
            @Param("normalizedPhones") Collection<String> normalizedPhones,
            @Param("excludeCustomerId") Long excludeCustomerId,
            @Param("excludeContactId") Long excludeContactId);

    /** 跨全公司按规范化公司名核心词包含匹配模糊相似客户（排除已精确命中或指定的客户 ID）。 */
    @Select("""
            <script>
            SELECT id AS customerId, name AS customerName, owner_user_id AS ownerUserId,
                   dept_id AS deptId, normalized_name AS normalizedName, domain
            FROM crm_customer
            WHERE deleted_millis = 0
              AND normalized_name LIKE #{likePattern} ESCAPE '\\\\'
              <if test="excludeCustomerIds != null and !excludeCustomerIds.isEmpty()">
                AND id NOT IN
                <foreach collection="excludeCustomerIds" item="id" open="(" separator="," close=")">#{id}</foreach>
              </if>
            ORDER BY id ASC
            LIMIT 20
            </script>
            """)
    List<CustomerExactCandidateRow> selectFuzzyCompanyMatches(
            @Param("likePattern") String likePattern,
            @Param("excludeCustomerIds") Collection<Long> excludeCustomerIds);

    /** 客户主表查重摘要映射行。 */
    record CustomerExactCandidateRow(
            long customerId,
            String customerName,
            Long ownerUserId,
            Long deptId,
            String normalizedName,
            String domain) {
    }

    /** 联系人与所属客户关联查重摘要映射行。 */
    record ContactExactCandidateRow(
            long customerId,
            String customerName,
            Long ownerUserId,
            Long deptId,
            String email,
            String normalizedEmail,
            String emailDomain,
            String mobile,
            String normalizedMobile,
            String whatsapp,
            String normalizedWhatsapp) {
    }
}

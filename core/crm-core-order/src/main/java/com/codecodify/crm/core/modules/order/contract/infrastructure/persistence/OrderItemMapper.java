package com.codecodify.crm.core.modules.order.contract.infrastructure.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

/**
 * 销售订单产品明细表（{@code crm_order_item}）MyBatis-Plus Mapper。
 */
@Mapper
public interface OrderItemMapper extends BaseMapper<OrderItemPO> {

    /** 查询指定销售订单下的全部未删除产品明细（按主键升序）。 */
    @Select("""
            SELECT *
            FROM crm_order_item
            WHERE order_id = #{orderId}
              AND deleted_millis = 0
            ORDER BY id ASC
            """)
    List<OrderItemPO> selectByOrderId(@Param("orderId") long orderId);

    /** 批量查询多个销售订单下的未删除产品明细。 */
    @Select("""
            <script>
            SELECT *
            FROM crm_order_item
            WHERE deleted_millis = 0
              AND order_id IN
              <foreach collection="orderIds" item="oid" open="(" separator="," close=")">
                #{oid}
              </foreach>
            ORDER BY order_id ASC, id ASC
            </script>
            """)
    List<OrderItemPO> selectByOrderIds(@Param("orderIds") Collection<Long> orderIds);

    /** 加锁查询指定产品是否仍被未删除的销售订单产品明细引用（供删除产品前的关联检查使用）。 */
    @Select("""
            SELECT id
            FROM crm_order_item
            WHERE product_id = #{productId} AND deleted_millis = 0
            ORDER BY id ASC
            LIMIT 1
            FOR UPDATE
            """)
    Long selectActiveIdByProductIdForUpdate(@Param("productId") long productId);

    /** 逻辑删除指定销售订单下的全部未删除产品明细。 */
    @Update("""
            UPDATE crm_order_item
            SET deleted_millis = #{deletedMillis},
                updater = #{operator},
                update_time = #{updateTime}
            WHERE order_id = #{orderId}
              AND deleted_millis = 0
            """)
    int logicalDeleteByOrderId(@Param("orderId") long orderId,
                               @Param("operator") long operator,
                               @Param("updateTime") Instant updateTime,
                               @Param("deletedMillis") long deletedMillis);
}

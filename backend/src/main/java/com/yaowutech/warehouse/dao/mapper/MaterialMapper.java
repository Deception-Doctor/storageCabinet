package com.yaowutech.warehouse.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yaowutech.warehouse.dao.entity.Material;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/**
 * 物料主表访问，累加与扣减都走单条原子更新。
 * @author warehouse
 * @since 2026-12-11
 */
public interface MaterialMapper extends BaseMapper<Material> {
    /**
     * 入库累加库存并刷新最近入库信息；单价为空时沿用原单价。
     * total_price 必须写在 quantity 赋值之前：MySQL 单表更新按从左到右求值，
     * 放在后面会读到已经累加过的 quantity 再加一次。
     */
    @Update("""
            UPDATE material
            SET unit_price = COALESCE(#{unitPrice}, unit_price),
                total_price = ROUND(COALESCE(#{unitPrice}, unit_price) * (quantity + #{delta}), 2),
                quantity = quantity + #{delta},
                last_in_time = #{lastInTime},
                last_in_user = #{lastInUser},
                location = COALESCE(#{location}, location),
                supplier = COALESCE(#{supplier}, supplier),
                updated_at = NOW()
            WHERE id = #{id}
            """)
    int increaseStock(@Param("id") Long id, @Param("delta") int delta, @Param("unitPrice") BigDecimal unitPrice,
            @Param("lastInTime") LocalDateTime lastInTime, @Param("lastInUser") String lastInUser,
            @Param("location") String location, @Param("supplier") String supplier);

    /**
     * 条件扣减库存，库存不足时不更新任何行；返回 0 表示库存不足或物料已不存在。
     * total_price 同样必须先于 quantity 求值，这里用扣减前的 quantity 计算剩余总价。
     */
    @Update("""
            UPDATE material
            SET total_price = ROUND(unit_price * (quantity - #{qty}), 2),
                quantity = quantity - #{qty},
                last_out_time = #{lastOutTime},
                last_out_user = #{lastOutUser},
                updated_at = NOW()
            WHERE id = #{id} AND quantity >= #{qty}
            """)
    int decreaseStock(@Param("id") Long id, @Param("qty") int qty,
            @Param("lastOutTime") LocalDateTime lastOutTime, @Param("lastOutUser") String lastOutUser);
}

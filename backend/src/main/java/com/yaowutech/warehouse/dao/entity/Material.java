package com.yaowutech.warehouse.dao.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 物料当前库存主表，名称与类型组合唯一。
 * @author warehouse
 * @since 2026-12-11
 */
@Data
@TableName("material")
public class Material {
    /** 数据库自增主键。 */
    @TableId(type = IdType.AUTO)
    private Long id;
    /** 物料名称。 */
    private String name;
    /** 物料类型。 */
    private String type;
    /** 当前库存数量。 */
    private Integer quantity;
    /** 单价（元）。 */
    private BigDecimal unitPrice;
    /** 总价格（元），等于单价乘以当前库存。 */
    private BigDecimal totalPrice;
    /** 最近入库时间。 */
    private LocalDateTime lastInTime;
    /** 最近入库人。 */
    private String lastInUser;
    /** 最近出库时间。 */
    private LocalDateTime lastOutTime;
    /** 最近出库人。 */
    private String lastOutUser;
    /** 物料位置。 */
    private String location;
    /** 供应商。 */
    private String supplier;
    /** 创建时间。 */
    private LocalDateTime createdAt;
    /** 最后修改时间。 */
    private LocalDateTime updatedAt;
}

package com.yaowutech.warehouse.dao.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 出入库台账，只增不改，记录发生时的物料快照。
 * @author warehouse
 * @since 2026-12-11
 */
@Data
@TableName("stock_record")
public class StockRecord {
    /** 数据库自增主键。 */
    @TableId(type = IdType.AUTO)
    private Long id;
    /** 物料主键。 */
    private Long materialId;
    /** 物料名称快照。 */
    private String materialName;
    /** 物料类型快照。 */
    private String materialType;
    /** IN 入库或 OUT 出库。 */
    private String bizType;
    /** 本次数量。 */
    private Integer quantity;
    /** 本次单价（元）。 */
    private BigDecimal unitPrice;
    /** 本次金额（元）。 */
    private BigDecimal totalPrice;
    /** 操作人。 */
    private String operator;
    /** 操作时间。 */
    private LocalDateTime operateTime;
    /** 客户，出库时填写。 */
    private String customer;
    /** 供应商，入库时填写。 */
    private String supplier;
    /** 物料位置快照。 */
    private String location;
    /** 创建时间。 */
    private LocalDateTime createdAt;
}

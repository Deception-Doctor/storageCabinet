package com.yaowutech.warehouse.dao.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 入库请求：名称与类型不存在则新建，存在则累加。
 * @author warehouse
 * @since 2026-12-11
 */
@Data
public class MaterialInDTO {
    /** 物料名称。 */
    @NotBlank
    @Size(max = 128)
    private String name;
    /** 物料类型，与名称共同确定唯一物料。 */
    @NotBlank
    @Size(max = 64)
    private String type;
    /** 本次入库数量，必须为正整数。 */
    @NotNull
    @Min(1)
    private Integer quantity;
    /** 单价（元），为空表示不更新单价。 */
    @DecimalMin(value = "0", message = "单价不能为负数")
    @Digits(integer = 10, fraction = 2, message = "单价最多两位小数")
    private BigDecimal unitPrice;
    /** 入库时间。 */
    @NotNull
    private LocalDateTime lastInTime;
    /** 入库人。 */
    @NotBlank
    @Size(max = 64)
    private String lastInUser;
    /** 物料位置。 */
    @Size(max = 255)
    private String location;
    /** 供应商。 */
    @Size(max = 255)
    private String supplier;
}

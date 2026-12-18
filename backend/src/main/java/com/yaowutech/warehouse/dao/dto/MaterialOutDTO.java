package com.yaowutech.warehouse.dao.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 出库请求：数量不得超库存，客户用于台账追溯。
 * @author warehouse
 * @since 2026-12-11
 */
@Data
public class MaterialOutDTO {
    /** 本次出库数量，必须为正整数。 */
    @NotNull
    @Min(1)
    private Integer quantity;
    /** 出库时间。 */
    @NotNull
    private LocalDateTime lastOutTime;
    /** 出库人。 */
    @NotBlank
    @Size(max = 64)
    private String lastOutUser;
    /** 客户。 */
    @Size(max = 255)
    private String customer;
}

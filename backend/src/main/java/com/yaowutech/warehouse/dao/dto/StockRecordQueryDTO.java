package com.yaowutech.warehouse.dao.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 台账管理页筛选与分页。
 * @author warehouse
 * @since 2026-12-11
 */
@Data
public class StockRecordQueryDTO {
    /** 物料名称包含的文本。 */
    @Size(max = 128)
    private String keyword;
    /** IN 或 OUT。 */
    @Size(max = 8)
    private String bizType;
    /** 页码从 1 开始。 */
    @Min(1)
    private Integer page = 1;
    /** 每页最多 500 条。 */
    @Min(1) @Max(500)
    private Integer pageSize = 20;
}

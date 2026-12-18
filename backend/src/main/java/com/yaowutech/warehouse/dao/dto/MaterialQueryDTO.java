package com.yaowutech.warehouse.dao.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 仓库列表筛选与分页。
 * @author warehouse
 * @since 2026-12-11
 */
@Data
public class MaterialQueryDTO {
    /** 物料名称包含的文本。 */
    @Size(max = 128)
    private String keyword;
    /** 物料类型精确匹配。 */
    @Size(max = 64)
    private String type;
    /** 页码从 1 开始。 */
    @Min(1)
    private Integer page = 1;
    /** 每页最多 500 条。 */
    @Min(1) @Max(500)
    private Integer pageSize = 20;
}

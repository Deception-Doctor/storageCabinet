package com.yaowutech.warehouse.common;

import java.util.List;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 接口使用的粗粒度能力及其完整细权限集合；权限组可配置，接口鉴权编码保持稳定。
 * 细权限编码必须与 warehouse.xml 中的 tb_permission 完全一致。
 * @author warehouse
 * @since 2026-12-11
 */
@Getter
@RequiredArgsConstructor
public enum PermissionCapability {
    BASIC_INFO("menu:basic-info", "基本信息", "MENU", List.of("menu:basic-info")),
    WAREHOUSE_MENU("menu:warehouse", "仓库管理", "MENU", List.of("menu:warehouse")),
    STOCK_RECORDS_MENU("menu:stock-records", "台账管理", "MENU", List.of("menu:stock-records")),
    WAREHOUSE_IN("warehouse:in", "入库操作", "OPERATION", List.of("warehouse:in")),
    WAREHOUSE_OUT("warehouse:out", "出库操作", "OPERATION", List.of("warehouse:out"));

    /** 接口与菜单校验的稳定编码。 */
    private final String code;
    /** 页面展示的能力名称。 */
    private final String name;
    /** MENU 菜单或 OPERATION 操作。 */
    private final String type;
    /** 整体授权所需的所有细权限，不允许部分授权扩张成完整能力。 */
    private final List<String> permissionCodes;
}

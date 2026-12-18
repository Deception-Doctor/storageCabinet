package com.yaowutech.warehouse.controller;

import com.yaowutech.helix.sdk.integratedtable.dto.IntegratedTablePageRes;
import com.yaowutech.warehouse.common.ApiResponse;
import com.yaowutech.warehouse.common.RequestTasks;
import com.yaowutech.warehouse.dao.dto.MaterialInDTO;
import com.yaowutech.warehouse.dao.dto.MaterialOutDTO;
import com.yaowutech.warehouse.dao.dto.MaterialQueryDTO;
import com.yaowutech.warehouse.dao.dto.StockRecordQueryDTO;
import com.yaowutech.warehouse.dao.entity.Material;
import com.yaowutech.warehouse.dao.entity.StockRecord;
import com.yaowutech.warehouse.service.MaterialService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.request.async.WebAsyncTask;

/**
 * 仓库物料与出入库台账接口，查看与操作分别鉴权，共用 60 秒请求期限。
 * @author warehouse
 * @since 2026-12-11
 */
@RestController
@RequestMapping("/api/materials")
@RequiredArgsConstructor
public class MaterialController {
    private final MaterialService service;
    private final RequestTasks tasks;

    /** 分页查询物料，支持名称关键字和类型筛选。 */
    @GetMapping
    @PreAuthorize("hasAuthority('menu:warehouse')")
    public WebAsyncTask<ApiResponse<IntegratedTablePageRes<Material>>> getPage(
            @Valid @ModelAttribute MaterialQueryDTO query) {
        return tasks.createRequestTask(() -> ApiResponse.success(service.getPage(query)));
    }

    /** 物料类型选项，供列表页筛选下拉使用。 */
    @GetMapping("/types")
    @PreAuthorize("hasAuthority('menu:warehouse')")
    public WebAsyncTask<ApiResponse<List<String>>> listTypes() {
        return tasks.createRequestTask(() -> ApiResponse.success(service.listTypes()));
    }

    /** 入库：名称加类型不存在则新建，存在则累加。 */
    @PostMapping("/in")
    @PreAuthorize("hasAuthority('warehouse:in')")
    public WebAsyncTask<ApiResponse<Void>> stockIn(@Valid @RequestBody MaterialInDTO request) {
        return tasks.createRequestTask(() -> { service.stockIn(request); return ApiResponse.success(null); });
    }

    /** 出库：库存不足直接拒绝。 */
    @PostMapping("/{id}/out")
    @PreAuthorize("hasAuthority('warehouse:out')")
    public WebAsyncTask<ApiResponse<Void>> stockOut(@PathVariable Long id, @Valid @RequestBody MaterialOutDTO request) {
        return tasks.createRequestTask(() -> { service.stockOut(id, request); return ApiResponse.success(null); });
    }

    /** 单物料台账，仓库页与台账页共用，任一菜单权限都放行。 */
    @GetMapping("/{id}/records")
    @PreAuthorize("hasAnyAuthority('menu:warehouse', 'menu:stock-records')")
    public WebAsyncTask<ApiResponse<List<StockRecord>>> getRecords(@PathVariable Long id) {
        return tasks.createRequestTask(() -> ApiResponse.success(service.getRecords(id)));
    }

    /** 台账管理页的全局分页。 */
    @GetMapping("/records")
    @PreAuthorize("hasAuthority('menu:stock-records')")
    public WebAsyncTask<ApiResponse<IntegratedTablePageRes<StockRecord>>> getRecordPage(
            @Valid @ModelAttribute StockRecordQueryDTO query) {
        return tasks.createRequestTask(() -> ApiResponse.success(service.getRecordPage(query)));
    }
}

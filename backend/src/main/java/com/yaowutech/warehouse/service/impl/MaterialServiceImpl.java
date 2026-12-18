package com.yaowutech.warehouse.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yaowutech.helix.sdk.integratedtable.dto.IntegratedTablePageRes;
import com.yaowutech.helix.sdk.integratedtable.service.IntegratedTablePaginationService;
import com.yaowutech.warehouse.common.ErrorEnum;
import com.yaowutech.warehouse.dao.dto.MaterialInDTO;
import com.yaowutech.warehouse.dao.dto.MaterialOutDTO;
import com.yaowutech.warehouse.dao.dto.MaterialQueryDTO;
import com.yaowutech.warehouse.dao.dto.StockRecordQueryDTO;
import com.yaowutech.warehouse.dao.entity.Material;
import com.yaowutech.warehouse.dao.entity.StockRecord;
import com.yaowutech.warehouse.dao.mapper.MaterialMapper;
import com.yaowutech.warehouse.dao.mapper.StockRecordMapper;
import com.yaowutech.warehouse.service.MaterialService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 出入库业务实现，主表变更与流水写入在同一事务内完成。
 * @author warehouse
 * @since 2026-12-11
 */
@Service
@RequiredArgsConstructor
public class MaterialServiceImpl implements MaterialService {
    private final MaterialMapper materials;
    private final StockRecordMapper records;
    private final IntegratedTablePaginationService pagination;

    /** 默认按最近更新倒序，便于刚入库的物料出现在首屏。 */
    @Override
    public IntegratedTablePageRes<Material> getPage(MaterialQueryDTO query) {
        var wrapper = Wrappers.<Material>lambdaQuery()
                .like(StringUtils.hasText(query.getKeyword()), Material::getName, query.getKeyword())
                .eq(StringUtils.hasText(query.getType()), Material::getType, query.getType())
                .orderByDesc(Material::getUpdatedAt)
                .orderByDesc(Material::getId);
        Page<Material> page = materials.selectPage(new Page<>(query.getPage(), query.getPageSize()), wrapper);
        return pagination.buildPageRes(page.getRecords(), page.getTotal(), query.getPage(), query.getPageSize());
    }

    /** 按现有库存去重取类型，不做单独的类型字典维护。 */
    @Override
    public List<String> listTypes() {
        return materials.selectObjs(Wrappers.<Material>lambdaQuery()
                        .select(Material::getType)
                        .groupBy(Material::getType))
                .stream()
                .map(String::valueOf)
                .toList();
    }

    /** 名称与类型共同确定物料，存在则累加数量并刷新入库信息。 */
    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void stockIn(MaterialInDTO request) {
        String name = request.getName().strip();
        String type = request.getType().strip();
        int quantity = request.getQuantity();
        BigDecimal amount = amount(request.getUnitPrice(), quantity);
        Material existing = materials.selectOne(Wrappers.<Material>lambdaQuery()
                .eq(Material::getName, name)
                .eq(Material::getType, type));
        if (existing == null) {
            Material row = new Material();
            row.setName(name);
            row.setType(type);
            row.setQuantity(quantity);
            row.setUnitPrice(request.getUnitPrice());
            row.setTotalPrice(amount);
            row.setLastInTime(request.getLastInTime());
            row.setLastInUser(request.getLastInUser().strip());
            row.setLocation(request.getLocation());
            row.setSupplier(request.getSupplier());
            materials.insert(row);
            writeRecord(row, "IN", quantity, request.getUnitPrice(), amount, row.getLastInUser(),
                    request.getLastInTime(), null, request.getSupplier(), request.getLocation());
            return;
        }
        materials.increaseStock(existing.getId(), quantity, request.getUnitPrice(), request.getLastInTime(),
                request.getLastInUser().strip(), request.getLocation(), request.getSupplier());
        writeRecord(existing, "IN", quantity, request.getUnitPrice(), amount, request.getLastInUser().strip(),
                request.getLastInTime(), null, request.getSupplier(), request.getLocation());
    }

    /** 扣减与库存校验在同一条 SQL 内完成，避免并发下超卖。 */
    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void stockOut(Long id, MaterialOutDTO request) {
        Material row = materials.selectById(id);
        if (row == null) {
            throw ErrorEnum.MATERIAL_NOT_FOUND.exception();
        }
        int affected = materials.decreaseStock(id, request.getQuantity(), request.getLastOutTime(),
                request.getLastOutUser().strip());
        if (affected == 0) {
            throw ErrorEnum.STOCK_INSUFFICIENT.exception();
        }
        writeRecord(row, "OUT", request.getQuantity(), row.getUnitPrice(),
                amount(row.getUnitPrice(), request.getQuantity()), request.getLastOutUser().strip(),
                request.getLastOutTime(), request.getCustomer(), null, row.getLocation());
    }

    /** 台账只读，最新的操作排在最前。 */
    @Override
    public List<StockRecord> getRecords(Long id) {
        return records.selectList(Wrappers.<StockRecord>lambdaQuery()
                .eq(StockRecord::getMaterialId, id)
                .orderByDesc(StockRecord::getOperateTime)
                .orderByDesc(StockRecord::getId));
    }

    /** 台账管理页跨物料查询，同样按操作时间倒序。 */
    @Override
    public IntegratedTablePageRes<StockRecord> getRecordPage(StockRecordQueryDTO query) {
        var wrapper = Wrappers.<StockRecord>lambdaQuery()
                .like(StringUtils.hasText(query.getKeyword()), StockRecord::getMaterialName, query.getKeyword())
                .eq(StringUtils.hasText(query.getBizType()), StockRecord::getBizType, query.getBizType())
                .orderByDesc(StockRecord::getOperateTime)
                .orderByDesc(StockRecord::getId);
        Page<StockRecord> page = records.selectPage(new Page<>(query.getPage(), query.getPageSize()), wrapper);
        return pagination.buildPageRes(page.getRecords(), page.getTotal(), query.getPage(), query.getPageSize());
    }

    /** 写一条不可变台账；物料名称与类型按发生时刻快照保存。 */
    private void writeRecord(Material material, String bizType, int quantity, BigDecimal unitPrice,
            BigDecimal amount, String operator, LocalDateTime operateTime, String customer,
            String supplier, String location) {
        StockRecord record = new StockRecord();
        record.setMaterialId(material.getId());
        record.setMaterialName(material.getName());
        record.setMaterialType(material.getType());
        record.setBizType(bizType);
        record.setQuantity(quantity);
        record.setUnitPrice(unitPrice);
        record.setTotalPrice(amount);
        record.setOperator(operator);
        record.setOperateTime(operateTime);
        record.setCustomer(customer);
        record.setSupplier(supplier);
        record.setLocation(location);
        records.insert(record);
    }

    /** 单价未维护时金额为空，不虚构价格。 */
    private BigDecimal amount(BigDecimal unitPrice, int quantity) {
        return unitPrice == null ? null : unitPrice.multiply(BigDecimal.valueOf(quantity)).setScale(2, RoundingMode.HALF_UP);
    }
}

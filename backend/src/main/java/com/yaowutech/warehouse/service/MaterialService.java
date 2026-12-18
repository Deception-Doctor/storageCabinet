package com.yaowutech.warehouse.service;

import com.yaowutech.helix.sdk.integratedtable.dto.IntegratedTablePageRes;
import com.yaowutech.warehouse.dao.dto.MaterialInDTO;
import com.yaowutech.warehouse.dao.dto.MaterialOutDTO;
import com.yaowutech.warehouse.dao.dto.MaterialQueryDTO;
import com.yaowutech.warehouse.dao.dto.StockRecordQueryDTO;
import com.yaowutech.warehouse.dao.entity.Material;
import com.yaowutech.warehouse.dao.entity.StockRecord;
import java.util.List;

/**
 * 编排物料库存与出入库台账。
 * @author warehouse
 * @since 2026-12-11
 */
public interface MaterialService {
    /** 按关键字、类型分页查询物料。 */
    IntegratedTablePageRes<Material> getPage(MaterialQueryDTO query);
    /** 当前库存中已出现的物料类型，供页面筛选下拉使用。 */
    List<String> listTypes();
    /** 入库：名称加类型不存在则新建，存在则累加，并写一条 IN 流水。 */
    void stockIn(MaterialInDTO request);
    /** 出库：条件扣减库存，库存不足直接拒绝，并写一条 OUT 流水。 */
    void stockOut(Long id, MaterialOutDTO request);
    /** 单物料台账，按操作时间倒序。 */
    List<StockRecord> getRecords(Long id);
    /** 台账管理页的全局分页，按操作时间倒序。 */
    IntegratedTablePageRes<StockRecord> getRecordPage(StockRecordQueryDTO query);
}

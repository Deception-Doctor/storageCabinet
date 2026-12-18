package com.yaowutech.warehouse.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yaowutech.warehouse.dao.entity.StockRecord;

/**
 * 台账只增不改，不提供更新和删除入口。
 * @author warehouse
 * @since 2026-12-11
 */
public interface StockRecordMapper extends BaseMapper<StockRecord> {
}

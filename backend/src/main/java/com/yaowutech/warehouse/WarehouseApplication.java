package com.yaowutech.warehouse;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 仓库出入库管理应用入口。
 * @author warehouse
 * @since 2026-12-11
 */
@SpringBootApplication
@MapperScan("com.yaowutech.warehouse.dao.mapper")
public class WarehouseApplication {
    /** 启动应用。 */
    public static void main(String[] args) {
        SpringApplication.run(WarehouseApplication.class, args);
    }
}

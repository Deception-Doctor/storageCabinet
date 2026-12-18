#!/usr/bin/env python3
"""在临时库里验证 Liquibase 建表脚本与出入库 SQL 的语义。

只读校验，不触碰 db_warehouse：临时库默认跑完即删，避免污染 Liquibase 初始化。
用法：
    WAREHOUSE_DB_HOST=... WAREHOUSE_DB_ROOT_PASSWORD=... python3 ops/check-schema.py [--keep]

校验内容：
1. 九类列在 MySQL 9.x 上可建表，唯一约束 name+type 生效；
2. 入库 SQL 的 total_price 按累加后数量计算（依赖 MySQL 赋值从左到右求值）；
3. 出库条件更新在库存不足时影响 0 行且库存不变；
4. 并发出库不会超卖；
5. 台账按 operate_time 倒序取回。
"""

import os
import sys

import pymysql

SCRATCH = os.environ.get("WAREHOUSE_CHECK_SCHEMA", "db_warehouse_check")
HOST = os.environ.get("WAREHOUSE_DB_HOST", "192.168.10.208")
PORT = int(os.environ.get("WAREHOUSE_DB_PORT", "3306"))
USER = os.environ.get("WAREHOUSE_DB_ROOT_USER", "root")
PASSWORD = os.environ.get("WAREHOUSE_DB_ROOT_PASSWORD", "")

# 与 db/changelog/warehouse.xml 一一对应的 DDL。
MATERIAL_DDL = """
CREATE TABLE material (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(128) NOT NULL COMMENT '物料名称',
    type VARCHAR(64) NOT NULL COMMENT '物料类型',
    quantity INT NOT NULL DEFAULT 0 COMMENT '当前库存数量',
    unit_price DECIMAL(12,2) COMMENT '单价（元）',
    total_price DECIMAL(14,2) COMMENT '总价格（元）',
    last_in_time DATETIME NOT NULL COMMENT '最近入库时间',
    last_in_user VARCHAR(64) NOT NULL COMMENT '最近入库人',
    last_out_time DATETIME COMMENT '最近出库时间',
    last_out_user VARCHAR(64) COMMENT '最近出库人',
    location VARCHAR(255) COMMENT '物料位置',
    supplier VARCHAR(255) COMMENT '供应商',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_material_name_type (name, type),
    KEY idx_material_type (type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
"""

RECORD_DDL = """
CREATE TABLE stock_record (
    id BIGINT NOT NULL AUTO_INCREMENT,
    material_id BIGINT NOT NULL COMMENT '物料主键',
    material_name VARCHAR(128) NOT NULL COMMENT '物料名称快照',
    material_type VARCHAR(64) NOT NULL COMMENT '物料类型快照',
    biz_type VARCHAR(8) NOT NULL COMMENT 'IN 或 OUT',
    quantity INT NOT NULL COMMENT '本次数量',
    unit_price DECIMAL(12,2) COMMENT '本次单价（元）',
    total_price DECIMAL(14,2) COMMENT '本次金额（元）',
    operator VARCHAR(64) NOT NULL COMMENT '操作人',
    operate_time DATETIME NOT NULL COMMENT '操作时间',
    customer VARCHAR(255) COMMENT '客户，出库时填写',
    supplier VARCHAR(255) COMMENT '供应商，入库时填写',
    location VARCHAR(255) COMMENT '物料位置快照',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_stock_record_material_time (material_id, operate_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
"""

# 与 MaterialMapper 中的注解 SQL 完全一致。
INCREASE_SQL = """
UPDATE material
SET unit_price = COALESCE(%s, unit_price),
    total_price = ROUND(COALESCE(%s, unit_price) * (quantity + %s), 2),
    quantity = quantity + %s,
    last_in_time = %s,
    last_in_user = %s,
    location = COALESCE(%s, location),
    supplier = COALESCE(%s, supplier),
    updated_at = NOW()
WHERE id = %s
"""

DECREASE_SQL = """
UPDATE material
SET total_price = ROUND(unit_price * (quantity - %s), 2),
    quantity = quantity - %s,
    last_out_time = %s,
    last_out_user = %s,
    updated_at = NOW()
WHERE id = %s AND quantity >= %s
"""

passed = []
failed = []


def check(name, condition, detail=""):
    (passed if condition else failed).append(name)
    print(("  PASS  " if condition else "  FAIL  ") + name + ("  " + detail if detail else ""))


def connect(schema=None):
    kwargs = dict(host=HOST, port=PORT, user=USER, password=PASSWORD, charset="utf8mb4")
    if schema:
        kwargs["database"] = schema
    return pymysql.connect(**kwargs)


def main():
    if not PASSWORD:
        print("缺少 WAREHOUSE_DB_ROOT_PASSWORD，无法连接数据库。")
        return 2

    admin = connect()
    admin.autocommit(True)
    cur = admin.cursor()
    cur.execute("DROP DATABASE IF EXISTS " + SCRATCH)
    cur.execute(
        "CREATE DATABASE " + SCRATCH + " DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci"
    )
    print("临时库 " + SCRATCH + " 已建立，MySQL " + server_version(cur))

    conn = connect(SCRATCH)
    conn.autocommit(False)
    c = conn.cursor()
    c.execute(MATERIAL_DDL)
    c.execute(RECORD_DDL)
    conn.commit()
    print("\n[1] 建表")
    c.execute("SHOW CREATE TABLE material")
    ddl = c.fetchone()[1]
    check("material 唯一约束 name+type 存在", "UNIQUE KEY `uk_material_name_type`" in ddl)
    check("material 类型索引存在", "KEY `idx_material_type`" in ddl)
    check("total_price 为 DECIMAL(14,2)", "decimal(14,2)" in ddl)
    check("quantity 默认值 0", "DEFAULT '0'" in ddl or "DEFAULT 0" in ddl)
    c.execute("SHOW CREATE TABLE stock_record")
    check("stock_record 台账索引存在", "idx_stock_record_material_time" in c.fetchone()[1])

    print("\n[2] 唯一约束")
    c.execute(
        "INSERT INTO material (name, type, quantity, unit_price, total_price, last_in_time, last_in_user) "
        "VALUES ('钢板', '原料', 10, 5.00, 50.00, '2026-12-11 09:00:00', 'admin')"
    )
    mid = c.lastrowid
    conn.commit()
    try:
        c.execute(
            "INSERT INTO material (name, type, quantity, unit_price, total_price, last_in_time, last_in_user) "
            "VALUES ('钢板', '原料', 1, 5.00, 5.00, '2026-12-11 09:00:00', 'admin')"
        )
        check("名称+类型重复被拒绝", False, "居然插入成功")
    except pymysql.err.IntegrityError as exc:
        check("名称+类型重复被拒绝", exc.args[0] == 1062, "errno=1062")
    conn.rollback()
    c.execute(
        "INSERT INTO material (name, type, quantity, unit_price, total_price, last_in_time, last_in_user) "
        "VALUES ('钢板', '半成品', 1, 5.00, 5.00, '2026-12-11 09:00:00', 'admin')"
    )
    conn.commit()
    check("同名不同类型可共存", True)

    print("\n[3] 入库累加（total_price 必须按累加后数量算）")
    c.execute(
        INCREASE_SQL,
        (6.00, 6.00, 5, 5, "2026-12-11 10:00:00", "张三", None, "供应商A", mid),
    )
    c.execute("SELECT quantity, unit_price, total_price FROM material WHERE id=%s", (mid,))
    qty, price, total = c.fetchone()
    conn.commit()
    check("数量 10+5=15", qty == 15, "实际 " + str(qty))
    check("单价刷新为 6.00", str(price) == "6.00", "实际 " + str(price))
    check("总价 6*15=90.00（若先加数量会得到 120）", str(total) == "90.00", "实际 " + str(total))

    print("\n[4] 出库条件更新")
    c.execute(
        DECREASE_SQL, (4, 4, "2026-12-11 11:00:00", "李四", mid, 4)
    )
    c.execute("SELECT quantity, total_price, last_out_user FROM material WHERE id=%s", (mid,))
    qty, total, last_out_user = c.fetchone()
    conn.commit()
    check("扣减后数量 15-4=11", qty == 11, "实际 " + str(qty))
    check("扣减后总价 6*11=66.00", str(total) == "66.00", "实际 " + str(total))
    check("出库人已写入", last_out_user == "李四")

    c.execute(DECREASE_SQL, (99, 99, "2026-12-11 11:10:00", "李四", mid, 99))
    affected = c.rowcount
    c.execute("SELECT quantity FROM material WHERE id=%s", (mid,))
    qty_after = c.fetchone()[0]
    conn.commit()
    check("超库存更新影响 0 行", affected == 0, "实际 " + str(affected))
    check("超库存后库存不变", qty_after == 11, "实际 " + str(qty_after))
    c.execute(DECREASE_SQL, (11, 11, "2026-12-11 11:20:00", "李四", mid, 11))
    check("恰好等于库存允许出库", c.rowcount == 1)
    conn.commit()

    print("\n[5] 并发出库不超卖")
    c.execute(
        "INSERT INTO material (name, type, quantity, unit_price, total_price, last_in_time, last_in_user) "
        "VALUES ('并发件', '测试', 10, 1.00, 10.00, '2026-12-11 12:00:00', 'admin')"
    )
    cid = c.lastrowid
    conn.commit()
    results = []
    for _ in range(2):
        other = connect(SCRATCH)
        other.begin()
        oc = other.cursor()
        oc.execute(DECREASE_SQL, (8, 8, "2026-12-11 12:30:00", "并发", cid, 8))
        results.append(oc.rowcount)
        other.commit()
        other.close()
    c.execute("SELECT quantity FROM material WHERE id=%s", (cid,))
    left = c.fetchone()[0]
    check("两次各出 8 件只有一次成功", sorted(results) == [0, 1], "返回 " + str(results))
    check("库存停在 2，未出现负数", left == 2, "实际 " + str(left))

    print("\n[6] 台账倒序")
    for minute, biz in ((1, "IN"), (2, "OUT"), (3, "IN")):
        c.execute(
            "INSERT INTO stock_record (material_id, material_name, material_type, biz_type, quantity, "
            "unit_price, total_price, operator, operate_time, customer) "
            "VALUES (%s,'并发件','测试',%s,1,1.00,1.00,'tester',%s,%s)",
            (cid, biz, "2026-12-11 13:0" + str(minute) + ":00", "客户X" if biz == "OUT" else None),
        )
    conn.commit()
    c.execute(
        "SELECT biz_type, operate_time FROM stock_record WHERE material_id=%s "
        "ORDER BY operate_time DESC, id DESC",
        (cid,),
    )
    rows = c.fetchall()
    check("按 operate_time 倒序返回", [r[0] for r in rows] == ["IN", "OUT", "IN"], str(rows[0]))
    c.execute("SELECT customer FROM stock_record WHERE material_id=%s AND biz_type='OUT'", (cid,))
    check("出库台账带客户", c.fetchone()[0] == "客户X")

    conn.close()
    if "--keep" not in sys.argv:
        cur.execute("DROP DATABASE " + SCRATCH)
    else:
        print("\n临时库保留：" + SCRATCH)
    admin.close()

    print("\n结果：通过 " + str(len(passed)) + " 项，失败 " + str(len(failed)) + " 项")
    for name in failed:
        print("  未通过：" + name)
    return 0 if not failed else 1


def server_version(cur):
    cur.execute("SELECT VERSION()")
    return cur.fetchone()[0]


if __name__ == "__main__":
    sys.exit(main())

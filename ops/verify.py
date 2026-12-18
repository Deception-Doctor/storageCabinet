#!/usr/bin/env python3
"""按需求中的五条验收标准验证出入库接口。

用法：
    WAREHOUSE_PASSWORD=<admin密码> python3 ops/verify.py
可选环境变量：
    WAREHOUSE_BASE_URL  默认 http://127.0.0.1:8081
    WAREHOUSE_USERNAME  默认 admin
"""

import json
import os
import sys
import urllib.error
import urllib.parse
import urllib.request
from datetime import datetime, timedelta

BASE = os.environ.get("WAREHOUSE_BASE_URL", "http://127.0.0.1:8081").rstrip("/")
USERNAME = os.environ.get("WAREHOUSE_USERNAME", "admin")
PASSWORD = os.environ.get("WAREHOUSE_PASSWORD", "")

results = []


def call(method, path, body=None, token=None):
    data = json.dumps(body).encode() if body is not None else None
    request = urllib.request.Request(BASE + path, data=data, method=method)
    request.add_header("Content-Type", "application/json")
    if token:
        request.add_header("Authorization", "Bearer " + token)
    try:
        with urllib.request.urlopen(request, timeout=30) as response:
            return response.status, json.loads(response.read() or b"{}")
    except urllib.error.HTTPError as error:
        raw = error.read()
        try:
            return error.code, json.loads(raw or b"{}")
        except json.JSONDecodeError:
            return error.code, {"raw": raw.decode(errors="replace")}


def check(name, ok, detail=""):
    results.append((name, ok, detail))
    print(("PASS  " if ok else "FAIL  ") + name + ("" if ok else "  -> " + detail))


def login():
    status, body = call("POST", "/ui/auth/login", {"username": USERNAME, "password": PASSWORD})
    if status != 200:
        sys.exit(f"登录失败：{status} {body}")
    return body["data"]["accessToken"]


def find_material(token, name, material_type):
    query = urllib.parse.urlencode({"keyword": name, "type": material_type, "page": 1, "pageSize": 20})
    status, body = call("GET", "/api/materials?" + query, token=token)
    if status != 200:
        sys.exit(f"查询列表失败：{status} {body}")
    for row in body["data"]["records"]:
        if row["name"] == name and row["type"] == material_type:
            return row
    return None


def records_of(token, material_id):
    status, body = call("GET", f"/api/materials/{material_id}/records", token=token)
    if status != 200:
        sys.exit(f"查询台账失败：{status} {body}")
    return body["data"]


def main():
    if not PASSWORD:
        sys.exit("请通过 WAREHOUSE_PASSWORD 提供管理员密码")

    token = login()
    stamp = datetime.now().strftime("%H%M%S")
    name = f"验收物料-{stamp}"
    material_type = "验收类型"
    now = datetime.now().replace(microsecond=0)

    # 用例 1：新物料入库后列表出现该行，数量正确，台账一条 IN。
    status, body = call("POST", "/api/materials/in", {
        "name": name, "type": material_type, "quantity": 10, "unitPrice": 12.5,
        "lastInTime": (now - timedelta(minutes=2)).isoformat(),
        "lastInUser": "验收员", "location": "A-01", "supplier": "验收供应商",
    }, token=token)
    check("用例1 新物料入库返回成功", status == 200, f"{status} {body}")
    row = find_material(token, name, material_type)
    check("用例1 列表出现该物料且数量为 10", row is not None and row["quantity"] == 10,
          f"row={row}")
    if row:
        check("用例1 总价格等于单价乘数量", str(row["totalPrice"]) in ("125.0", "125.00"),
              f"totalPrice={row.get('totalPrice')}")
        items = records_of(token, row["id"])
        check("用例1 台账有一条 IN 记录", len(items) == 1 and items[0]["bizType"] == "IN",
              f"records={items}")

    # 用例 2：同一名称加类型再次入库，数量累加，台账新增一条 IN。
    status, body = call("POST", "/api/materials/in", {
        "name": name, "type": material_type, "quantity": 5, "unitPrice": 12.5,
        "lastInTime": (now - timedelta(minutes=1)).isoformat(),
        "lastInUser": "验收员", "location": "A-01", "supplier": "验收供应商",
    }, token=token)
    check("用例2 重复入库返回成功", status == 200, f"{status} {body}")
    row = find_material(token, name, material_type)
    check("用例2 数量累加为 15", row is not None and row["quantity"] == 15, f"row={row}")
    if row:
        items = records_of(token, row["id"])
        check("用例2 台账新增第二条 IN", len(items) == 2 and all(i["bizType"] == "IN" for i in items),
              f"records={items}")

    # 用例 3：出库成功库存减少，台账新增 OUT 记录且含客户。
    status, body = call("POST", f"/api/materials/{row['id']}/out", {
        "quantity": 4, "lastOutTime": now.isoformat(),
        "lastOutUser": "验收员", "customer": "验收客户",
    }, token=token)
    check("用例3 出库返回成功", status == 200, f"{status} {body}")
    row = find_material(token, name, material_type)
    check("用例3 库存减少为 11", row is not None and row["quantity"] == 11, f"row={row}")
    if row:
        items = records_of(token, row["id"])
        out_items = [i for i in items if i["bizType"] == "OUT"]
        check("用例3 台账新增 OUT 且记录客户",
              len(out_items) == 1 and out_items[0]["customer"] == "验收客户",
              f"records={items}")

        # 用例 5：台账按操作时间倒序，且没有任何编辑删除入口。
        ordered = all(
            (items[i]["operateTime"], items[i]["id"]) >= (items[i + 1]["operateTime"], items[i + 1]["id"])
            for i in range(len(items) - 1)
        )
        check("用例5 台账按操作时间倒序", ordered, f"records={items}")
        status, _ = call("POST", f"/api/materials/{row['id']}/records", token=token)
        check("用例5 台账没有写入入口", status in (405, 403), f"{status}")

        # 用例 4：出库数量大于库存时被拦截。
        status, body = call("POST", f"/api/materials/{row['id']}/out", {
            "quantity": row["quantity"] + 1, "lastOutTime": now.isoformat(),
            "lastOutUser": "验收员", "customer": "验收客户",
        }, token=token)
        message = (body.get("error") or {}).get("message", "")
        check("用例4 超库存出库被拦截并提示", status == 409 and "库存" in message,
              f"{status} {body}")
        after = find_material(token, name, material_type)
        check("用例4 被拦截后库存未变化", after is not None and after["quantity"] == row["quantity"],
              f"after={after}")

    failed = [name for name, ok, _ in results if not ok]
    print()
    print(f"共 {len(results)} 项，通过 {len(results) - len(failed)} 项")
    if failed:
        print("未通过：" + "、".join(failed))
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())

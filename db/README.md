# db · 建库脚本

## 为什么有这份脚本

`application.properties` 里是 `spring.jpa.hibernate.ddl-auto=none`，也就是 **Hibernate 不会自动建表**，
而 main 分支此前没有任何 `.sql` 文件，任何人拉下代码都无法启动。这里补上合并版建表脚本。

## 文件

| 文件 | 内容 |
|---|---|
| `schema.sql` | 9 张表的 DDL（含索引、外键、CHECK 约束） |
| `seed.sql` | 6 个站点/枢纽的拓扑与经纬度，`findRoute()` 依赖它 |

## 用法

```bash
mysql -u root -p test < db/schema.sql
mysql -u root -p test < db/seed.sql
```

脚本幂等：`schema.sql` 开头会按依赖顺序 `DROP TABLE IF EXISTS`，可反复执行。

> 数据库名沿用 `application.properties` 里的 `test`。
> 建议后续改成 `sdsc5003`，但那需要同步修改配置文件，留给团队统一决定。

## 与 `member1/database-auth` 分支 schema 的差异

成员的 schema 是在 Courier 子系统合并前写的，两者不能直接互换：

| 差异 | 说明 |
|---|---|
| 新增 `courier`、`courier_task` 两张表 | CourierService 需要 |
| `delivery_order` 新增 8 列 | `pickup_real_address`、4 个经纬度、`pickup_warehouse_id`、`delivery_warehouse_id`、`delivery_real_address` |
| `status` 列加宽到 `VARCHAR(32)` | `WAITING_DELIVERY_COURIER` 有 22 个字符，原来 `VARCHAR(20)` 会截断 |
| `delivery_order.rider_id` **去掉外键** | Java 代码用 `-1` 表示「未分配」，有外键时插入会失败 |
| 保留 `order_status_log` | 成员2 的两个触发器会往里写 `from_status/to_status` |
| `errand_order_detail` | 成员1 设计的跑腿扩展表，目前 Java 尚未使用（核销码已改放在 `delivery_order.verify_code`） |
| 增加查询索引 | `(status, current_position, next_position)` 等，配合第 6 节的索引策略 |

## 与 `sql/order-workflow.sql` 的关系

两者内容重叠，用途不同：

| 文件 | 用途 |
|---|---|
| `db/schema.sql` | **新建库**：一次建好 9 张表、索引、外键和两个状态触发器 |
| `sql/order-workflow.sql` | **已有库升级**：只做 ALTER + 建日志表 + 建触发器 |

全新环境只跑 `db/schema.sql` 即可，不需要再跑迁移；已经按旧 schema 建好的库才需要跑
`sql/order-workflow.sql`。两者不要在同一库上重复执行。

## 合并提醒

`member1/database-auth` 分支里也有一份 `db/schema.sql` 和 `db/README.md`，
与本文内容不同（那份是 Courier 子系统合并前写的，缺 `courier`/`courier_task` 表和跑腿三字段）。
两者合并时会产生冲突，**保留本目录这份**（它是超集），再把成员1 的 `generate_seed.py`
和 `docs/database-design.md` 一起带进来。


## 账号与数据

表里不写死任何密码哈希。用户、骑手、跑腿员一律走注册接口生成 BCrypt：

```bash
curl -X POST http://localhost:8080/api/register/CourierRegister \
  -H "Content-Type: application/json" \
  -d '{"phone":"13900139002","password":"123456","name":"Courier2","position":"中环站"}'
```

订单通过 `POST /api/orders/createOrder` 创建，传真实地址与经纬度，后端用 Haversine 自动匹配最近站点并计算路线与费用。

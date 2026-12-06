# 后端实现说明

后端基于 Spring Boot 4 + Spring Data JPA + MySQL，负责账号鉴权、订单生命周期、跑腿核销、干线接力和末端配送。

## 1. 鉴权与角色

JWT 中携带账号 ID（`sub`）与角色（`role`），请求通过 `Authorization: Bearer <token>` 传递。

| 角色 | 权限范围 |
|---|---|
| `USER` | 创建订单、查询本人订单与详情 |
| `RIDER` | 跑腿单的接单 / 取货 / 核销；干线接力：可接订单、批量接单、确认交接 |
| `COURIER` | 物流末端的待取件 / 待送货、完成取件、确认送达 |

接口按角色收紧：`/api/courier/**` 需要 `COURIER`，`/api/orders/**` 需要登录；
Controller 再校验账号归属，`courierId` 与 token 不符返回 `403`，访问他人订单按不存在处理（`404`）。

登录失败返回 `401`；手机号重复或状态冲突返回 `409`；参数与业务校验返回 `400`。
错误响应统一为 `{"code": ..., "data": null, "message": "..."}`。

## 2. 订单模型

两类订单共用 `delivery_order` 表，通过 `business_type` 区分：`"0"` 物流、`"1"` 跑腿。

### 物流单

```
WAITING_PICKUP_COURIER → PICKING_UP → PENDING → ACCEPTED
   →（到终点）WAITING_DELIVERY_COURIER → DELIVERING → DELIVERED
   →（未到终点）回到 PENDING，由下一站骑手继续
```

### 跑腿单

```
ERRAND_PENDING → ERRAND_ACCEPTED → ERRAND_IN_TRANSIT → DELIVERED
```

跑腿单不经过站点，下单时生成 4 位核销码并保存在 `verify_code`；
该字段只通过订单详情接口返回给下单用户，普通列表不返回。

## 3. 并发与一致性

- 接单、取货、送达均在事务内对订单与配送人员加行锁（`SELECT ... FOR UPDATE`）；
- 批量接单按订单 ID 排序加锁，避免并发死锁；
- 骑手 / 快递员的忙闲状态与订单状态在同一事务内更新；
- 重复接单、非法状态跳转返回 `409`。

## 4. 状态审计

数据库通过两个触发器（`sql/order-workflow.sql`）校验订单状态：

1. 初始状态必须符合业务类型（物流 `WAITING_PICKUP_COURIER`、跑腿 `ERRAND_PENDING`）；
2. 后续跳转必须落在允许的状态迁移内，否则直接拒绝；
3. 每次变更写入 `order_status_log`（`from_status`、`to_status`、`changed_at`）。

因此订单状态流转在数据库层也有约束，而不只依赖应用代码。

## 5. 核销码

- 跑腿单创建时生成 4 位数字码，保存在 `delivery_order.verify_code`；
- 实体上标注 `@JsonIgnore`，避免在普通订单响应中泄漏；
- 只有下单用户调用 `GET /api/orders/{orderId}` 时随订单返回；
- 骑手送达时提交该码，服务端使用常量时间比较；错误返回 `400`，订单保持「配送中」。

## 6. 配置与运行

| 配置 | 默认值 | 说明 |
|---|---|---|
| `DB_URL` | `jdbc:mysql://localhost:3306/teamwork` | 数据库连接 |
| `DB_USER` | `root` | 数据库用户 |
| `DB_PASSWORD` | 空 | 数据库密码 |
| `APP_JWT_SECRET` | 启动时随机生成 | 固定密钥可避免重启后重新登录 |

数据库结构由 `db/init.sql` 初始化，应用侧使用 `ddl-auto=none`，不依赖 Hibernate 建表。

使用 MariaDB 时需指定方言，否则 Hibernate 会生成 MariaDB 不支持的 `FOR UPDATE OF`：

```bash
./mvnw spring-boot:run -Dspring-boot.run.arguments="--spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.MariaDBDialect"
```

站点写接口默认关闭，演示站点由 `db/generate_seed.py` 在初始化时导入。

# 接口契约（以 `main` 代码为准，2026-12-05 更新）

> 本文逐行核对 `controller/`、`entity/`、`service/` 后写成，不是转抄聊天记录。
> 成员2 的 `ORDER_WORKFLOW.md` 与 `sql/order-workflow.sql` 已合并进 main，本文与其一致。

- **Base URL**：`http://localhost:8080`
- **数据格式**：`application/json`
- **鉴权**：`Authorization: Bearer <token>`
- **错误格式**：`{"code": 400, "data": null, "message": "中文提示"}`

## 0. 鉴权矩阵（重要变化）

JWT 现在同时携带账号 ID 与角色：`sub` = 账号 id，`role` = `USER` / `RIDER` / `COURIER`。
**旧 token 全部失效，升级后必须重新登录一次。**

| 路径 | 要求 |
|---|---|
| `/api/login/**`、`/api/register/**`、`/error` | 公开 |
| `GET /api/warehouse/getWarehouse` | 公开（站点下拉用） |
| `/api/Manager/**` | `denyAll`（仓库写接口暂时关闭，开发仓库用 `db/generate_seed.py` 导入） |
| `/api/courier/**` | `ROLE_COURIER`，且路径里的 `courierId` 必须等于 token 账号 |
| `/api/orders/**` | 任意已登录账号，具体角色在 Controller 内校验 |

常见状态码：`401` 未登录 / token 失效 / **登录凭据错误**、`403` 角色或账号不符、
`409` 状态冲突或手机号重复、`400` 业务校验错误。

> 注意：**登录失败也返回 401**，消息统一为「手机号或密码错误」。
> 前端拦截器必须区分「登录接口的 401」与「受保护接口的 401」，否则输错密码会被误判为登录失效。

## 1. 认证与注册

| 方法 | 路径 | 请求体 | 响应 |
|---|---|---|---|
| POST | `/api/register/UserRegister` | `{phone, password, name}` | `Result<AppUser>` |
| POST | `/api/register/RiderRegister` | `{phone, password, name, position}` | `Result<Rider>` |
| POST | `/api/register/CourierRegister` | `{phone, password, name, position}` | `Result<Courier>` |
| POST | `/api/login/UserLogin` | `{phone, password}` | `{UserID, token}` |
| POST | `/api/login/RiderLogin` | `{phone, password}` | `{UserID, token}` |
| POST | `/api/login/CourierLogin` | `{phone, password}` | `{UserID, token}` |

`position` 是站点名称，必须与 `warehouse.name` 完全一致。响应字段是 **`UserID`**（大写）。

## 2. 用户端订单

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/api/orders/createOrder` | 下单（身份取自 token，请求体里的 `userId` 被忽略） |
| GET | `/api/orders?page=1&pageSize=20` | 本人订单分页，返回 `{items, page, pageSize, hasMore}` |
| GET | `/api/orders/{orderId}` | 本人订单详情，返回 `{order, verifyCode}`；物流单的核销码为 `null` |

`POST /api/orders/createOrder`：

```json
{
  "businessType": "0",
  "weightKg": 5,
  "itemDesc": "文件",
  "pickupRealAddress": "中环皇后大道中1号",
  "pickupLongitude": 114.1582,
  "pickupLatitude": 22.2819,
  "deliveryRealAddress": "铜锣湾轩尼诗道500号",
  "deliveryLongitude": 114.1850,
  "deliveryLatitude": 22.2800
}
```

- `businessType = "0"`（物流）：必须传 `weightKg > 0`；后端按坐标找最近站点、BFS 算路线；初始状态 `WAITING_PICKUP_COURIER`；费用 = 站段数 × 重量单价 + 末端 10 元。
- `businessType = "1"`（跑腿）：必须传 `errandType`（`buy`/`send`/`collect`），可选 `pickupCode`（≤255）；**不计算站点与路线**，初始状态 `ERRAND_PENDING`，后端生成 4 位 `verifyCode`（只返回给下单用户），`expectedFee` 为空。

## 3. 干线骑手（RIDER，站点 ↔ 站点）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/orders/rider/{riderId}/available?destWarehouseName=站点名` | 本站点到目的站的可接订单（**新接口，接单大厅终于有了**） |
| POST | `/api/orders/dispatch-batch?riderId={id}` | body 为订单 id 数组；同起点同终点；行锁 + 忙闲校验 |
| GET | `/api/orders/rider/{riderId}/current-dispatch` | 当前未完成行程 |
| PUT | `/api/orders/dispatch/{dispatchId}/deliver` | 完成本段 |

`nextPosition` 的赋值已修复：`A→B→C` 送完 `A→B` 后是「当前位置 B、下一站 C」，两跳订单不再需要多送一趟。到终点后进入 `WAITING_DELIVERY_COURIER`。

## 4. 跑腿单（RIDER 直接接单）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/orders/errands?scope=available\|mine&page=&pageSize=` | 待接 / 我的跑腿单，返回 `OrderPage` |
| POST | `/api/orders/errands/{orderId}/claim` | 接单：`ERRAND_PENDING → ERRAND_ACCEPTED`，骑手置 `BUSY` |
| PUT | `/api/orders/errands/{orderId}/pickup` | 确认取货：`ERRAND_ACCEPTED → ERRAND_IN_TRANSIT` |
| PUT | `/api/orders/errands/{orderId}/deliver` | body `{"verifyCode":"0123"}`；校验通过 `→ DELIVERED`，骑手恢复 `free` |

失败语义：非本人订单 `404`，状态不允许 `409`，核销码错误 `400「核销码错误」`。
核销码比较使用常量时间比较，且 `verifyCode` 在实体上是 `@JsonIgnore`，普通订单响应不会泄漏。

## 5. 物流末端（COURIER，家 ↔ 站点）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/courier/{courierId}/pending-pickup` | 本站点待上门取件 |
| GET | `/api/courier/{courierId}/pending-delivery` | 本站点待送货到家 |
| POST | `/api/courier/{courierId}/take-pickup/{orderId}` | 接取件单 → `PICKING_UP` |
| PUT | `/api/courier/task/{taskId}/complete-pickup` | 完成取件 → `PENDING`（同站直接 `WAITING_DELIVERY_COURIER`） |
| POST | `/api/courier/{courierId}/take-delivery/{orderId}` | 接送货单 → `DELIVERING` |
| PUT | `/api/courier/task/{taskId}/complete-delivery` | 完成送达 → `DELIVERED` |
| GET | `/api/courier/{courierId}/tasks` | 我的进行中任务（仅 `DISPATCHED`） |

所有接口都要求 `ROLE_COURIER`，且 `courierId` 必须等于 token 里的账号 id（否则 403）。
`take-*` / `complete-*` 返回对象或中文字符串，前端按文本兜底。

## 6. 状态机

### 物流单（businessType `"0"`）

```
WAITING_PICKUP_COURIER ──take-pickup──▶ PICKING_UP
PICKING_UP ──complete-pickup──▶ PENDING（同站则直接 WAITING_DELIVERY_COURIER）
PENDING ──dispatch-batch──▶ ACCEPTED
ACCEPTED ──deliver(未到终点)──▶ PENDING
ACCEPTED ──deliver(到终点)──▶ WAITING_DELIVERY_COURIER
WAITING_DELIVERY_COURIER ──take-delivery──▶ DELIVERING
DELIVERING ──complete-delivery──▶ DELIVERED
```

### 跑腿单（businessType `"1"`）

```
ERRAND_PENDING ──claim──▶ ERRAND_ACCEPTED ──pickup──▶ ERRAND_IN_TRANSIT ──deliver+核销──▶ DELIVERED
```

### 数据库约束

`sql/order-workflow.sql`（或本项目 `db/schema.sql`）里的两个触发器会：
1. 校验初始状态（物流必须是 `WAITING_PICKUP_COURIER`、跑腿必须是 `ERRAND_PENDING`）；
2. 校验每一次状态跳转是否合法，非法跳转直接 `SIGNAL SQLSTATE '45000'`；
3. 把 `from_status / to_status / changed_at` 写入 `order_status_log`。

因为触发器会拒绝非法跳转，应用侧必须严格按照上面的顺序调用接口。

## 7. 字段速查（`DeliveryOrder`）

`id, userId, businessType, errandType, pickupCode, verifyCode(仅详情), pickupAddress,
deliveryAddress, pickupRealAddress, pickupLongitude, pickupLatitude, deliveryRealAddress,
deliveryLongitude, deliveryLatitude, pickupWarehouseId, deliveryWarehouseId, itemDesc,
weightKg, status, riderId(null 未分配), expectedFee, createdAt, updatedAt, route, nfRoute,
currentPosition, nextPosition`

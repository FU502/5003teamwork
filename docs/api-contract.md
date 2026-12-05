# 接口契约（以 main 分支代码为准）

> 生成方式：逐行读 `controller/` 与 `entity/`，不是从 FU502 那份 AI 生成的文档抄的。
> 那份文档里 `createOrder` 的入参已经过期（旧版传站点名，现版传真实地址 + 经纬度）。

- **Base URL**：`http://localhost:8080`
- **数据格式**：`application/json`
- **鉴权**：`Authorization: Bearer <token>`（`LoginResponse` 返回 `token`）
- **错误格式**：HTTP 400/500 + `{"code": 400, "data": null, "message": "中文提示"}`

## 1. 认证与注册

| 方法 | 路径 | 请求体 | 响应 |
|---|---|---|---|
| POST | `/api/register/UserRegister` | `{phone, password, name}` | `Result<AppUser>` |
| POST | `/api/register/RiderRegister` | `{phone, password, name, position}` | `Result<Rider>` |
| POST | `/api/register/CourierRegister` | `{phone, password, name, position}` | `Result<Courier>` |
| POST | `/api/login/UserLogin` | `{phone, password}` | `{UserID, token}` |
| POST | `/api/login/RiderLogin` | `{phone, password}` | `{UserID, token}` |
| POST | `/api/login/CourierLogin` | `{phone, password}` | `{UserID, token}` |

注意：

- `position` 是**站点名称**，必须与 `warehouse.name` 完全一致，否则报「无注册地点 / 所属站点不存在」。
- 响应字段是 **`UserID`**（大写），Jackson 不会转成 `userId`。
- 三个登录接口返回同一个结构，`UserID` 分别对应用户 / 骑手 / 跑腿员的 id；token 的 subject 只有手机号，**不含角色**，前端必须自己记录从哪个接口登录的。

## 2. 站点

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/warehouse/getWarehouse` | 返回全部站点（含经纬度、层级、父站点） |
| POST | `/api/Manager/AddWareHouse` | 新增站点 |

## 3. 用户下单

`POST /api/orders/createOrder`

```json
{
  "userId": 1,
  "businessType": "1",
  "pickupRealAddress": "中环皇后大道中1号",
  "pickupLongitude": 114.1582,
  "pickupLatitude": 22.2819,
  "deliveryRealAddress": "铜锣湾轩尼诗道500号",
  "deliveryLongitude": 114.1850,
  "deliveryLatitude": 22.2800,
  "itemDesc": "文件一份",
  "weightKg": 5.0
}
```

- `businessType`：`"0"` 物流 / `"1"` 跑腿（字符串）
- 坐标必填，后端用 Haversine 找最近站点，再 BFS 算干线路线
- 费用 = 站段数 × 重量单价 + 末端固定 10 元；重量单价 `≤20kg: 10`、`≤40kg: 20`、`>40kg: 30`
- 返回完整订单：`route`（如 `"3-1-4"`）、`currentPosition`、`nextPosition`、`expectedFee`，初始状态 `WAITING_PICKUP_COURIER`

## 4. 干线骑手（Rider，站点 ↔ 站点）

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/api/orders/dispatch-batch?riderId={id}` | body 为订单 id 数组，如 `[1,2]`；要求订单同起点同终点、骑手空闲 |
| GET | `/api/orders/rider/{riderId}/current-dispatch` | 当前未完成行程；没有则抛异常「该骑手目前没有进行中的派送任务」 |
| PUT | `/api/orders/dispatch/{dispatchId}/deliver` | 完成本段；订单推进到下一站或转末端 |

> ⚠️ 干线**没有「待接单列表」接口**：`OrderService.findMatchingOrders()` 存在但未暴露到 Controller。
> 因此干线骑手端目前做不出接单大厅，只有末端跑腿端可以。

## 5. 末端跑腿（Courier，家 ↔ 站点）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/courier/{courierId}/pending-pickup` | 本站点待上门取件的订单 |
| GET | `/api/courier/{courierId}/pending-delivery` | 本站点待送货到家的订单 |
| POST | `/api/courier/{courierId}/take-pickup/{orderId}` | 接取件单 → 订单 `PICKING_UP`，返回 `CourierTask` |
| PUT | `/api/courier/task/{taskId}/complete-pickup` | 完成取件 → 订单进干线 `PENDING`（同站则直接 `WAITING_DELIVERY_COURIER`） |
| POST | `/api/courier/{courierId}/take-delivery/{orderId}` | 接送货单 → 订单 `DELIVERING` |
| PUT | `/api/courier/task/{taskId}/complete-delivery` | 完成送达 → 订单 `DELIVERED` |
| GET | `/api/courier/{courierId}/tasks` | 我的进行中任务（只返回 `DISPATCHED`） |

业务规则（`CourierService`）：

- 跑腿员必须 `free` 才能接单，接单后置 `BUSY`，完成后恢复 `free`
- 订单的 `pickupWarehouseId` / `deliveryWarehouseId` 必须等于跑腿员的 `stationId`
- `take-*` / `complete-*` 成功时返回对象或中文字符串（**不是统一 `Result` 包装**），前端按文本兜底

## 6. 状态机

```
WAITING_PICKUP_COURIER  待上门取件
        │ take-pickup
PICKING_UP              取件中
        │ complete-pickup
PENDING                 待干线接单
        │ dispatch-batch
ACCEPTED                干线运输中
        │ deliver（未到终点则回到 PENDING，换下一站骑手）
WAITING_DELIVERY_COURIER 待送货到家
        │ take-delivery
DELIVERING              送货中
        │ complete-delivery
DELIVERED               已送达
```

另有 `CANCELLED`（当前无接口触发）。
`courier_task.status` 只有 `DISPATCHED` 与 `COMPLETED` 两个值。

## 7. 字段速查（`DeliveryOrder`）

`id, userId, businessType, pickupAddress(站点名), deliveryAddress(站点名), pickupRealAddress,
pickupLongitude, pickupLatitude, deliveryRealAddress, deliveryLongitude, deliveryLatitude,
pickupWarehouseId, deliveryWarehouseId, itemDesc, weightKg, status, riderId(-1 未分配),
expectedFee, createdAt, updatedAt, route, nfRoute, currentPosition, nextPosition`

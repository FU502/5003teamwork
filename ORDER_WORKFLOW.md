# 物流与跑腿订单流程说明

订单后端使用 Spring Boot、Spring Security、Spring Data JPA 和 MySQL，负责用户订单查询、物流与跑腿状态流转、并发接单和数据库状态日志。

## 本次修改

- 用户可分页查询本人订单、查看本人订单详情。下单用户由 Bearer Token 决定，旧客户端提交的 `userId` 不参与身份判断。
- 干线骑手可按目的站查看可接订单。批量接单、末端接取件和接送件、跑腿接单均在事务内加行锁。批量接单按订单 ID 固定加锁顺序，同一骑手或快递员的忙闲更新也受锁保护。
- 修正干线多站路线。完成 `A → B` 后，`A → B → C` 的订单会更新为当前位置 `B`、下一站 `C`。到达终点后才进入末端送货。同站订单取件后直接进入末端送货。
- 跑腿订单跳过站点计算，支持骑手接单、取货和核销送达。下单用户从详情接口获取四位字符串核销码，其他订单响应不返回该码。
- MySQL 触发器限制初始状态和后续跳转，在同一事务中写入 `order_status_log`。重复接单或状态冲突返回 HTTP `409`，错误核销码返回 `400`。

## 前后端联调

订单和快递员接口需要 `Authorization: Bearer <token>`。本次 JWT 带账号 ID 和角色，已有客户端需要登录一次刷新 Token。部署时可通过环境变量 `APP_JWT_SECRET` 配置至少 32 字节随机值的 Base64 字符串。省略时进程启动会生成临时密钥，重启后需要重新登录。

| 接口 | 调用方 | 请求或返回 |
| --- | --- | --- |
| `POST /api/orders/createOrder` | 用户 | `businessType` 为 `"0"`（物流）或 `"1"`（跑腿）。两类均传真实地址和坐标。物流传 `weightKg`，跑腿传 `errandType`（`buy`、`send`、`collect`）及可选 `pickupCode` |
| `GET /api/orders?page=1&pageSize=20` | 用户 | `items`、`page`、`pageSize`、`hasMore` |
| `GET /api/orders/{orderId}` | 下单用户 | `order` 和 `verifyCode`，物流单的核销码为空 |
| `GET /api/orders/rider/{riderId}/available?destWarehouseName=站点名` | 干线骑手 | 当前站点至目的站的待接单列表 |
| `POST /api/orders/dispatch-batch?riderId={riderId}` | 干线骑手 | 请求体为订单 ID 数组 |
| `GET /api/orders/errands?scope=available` | 骑手 | 跑腿待接单列表。传 `scope=mine` 查询本人订单，两种范围均支持分页 |
| `POST /api/orders/errands/{orderId}/claim` | 骑手 | 接跑腿单 |
| `PUT /api/orders/errands/{orderId}/pickup` | 接单骑手 | 确认取货 |
| `PUT /api/orders/errands/{orderId}/deliver` | 接单骑手 | 请求体例如 `{"verifyCode":"0123"}` |

物流干线送达和 `/api/courier/**` 的原有路径保持可用。干线行程和末端任务仅允许本人操作，路由上已有的账号 ID 必须与 Token 一致。

## MySQL 迁移

新建测试库时，从仓库根目录用 MySQL 客户端执行 `SOURCE db/init.sql`。它依次导入基础表和本迁移。数据库账号、配置和造数命令见 [数据库初始化与认证联调](db/README.md)。在确认基础表已存在的旧库中，可以按下面的命令单独执行一次迁移。应用保持 `ddl-auto=none`。

```sh
mysql -u "$DB_USER" -p "$DB_NAME" < sql/order-workflow.sql
```

已有订单不补写历史日志。共享库中的旧跑腿数据如果曾走物流状态，需要与数据库负责人核对后再迁移。若组内已单独加入同名字段或触发器，先合并迁移内容，避免重复创建。

跑腿运费与自动派单由调度服务接入。当前跑腿单可手动接单，未产生费用时 `expectedFee` 为空。预分派可更新待接单且尚未分派的跑腿订单的 `rider_id`，接单接口随后核对骑手归属。

## 报告第 4 节可用内容

```mermaid
flowchart LR
    U[用户端] -->|HTTP JSON| A[JWT 认证与角色校验]
    R[骑手和快递员端] -->|HTTP JSON| A
    A --> C[Spring MVC 控制器]
    C --> S[订单与配送服务]
    S -->|JPA 事务与行级锁| O[(MySQL 订单与任务)]
    O -->|状态变更触发器| L[(订单状态日志)]
```

物流订单经过上门取件、干线运输和末端送货。同站订单跳过干线，多站订单到达中间站后回到下一段的待接单状态。跑腿订单从待接单进入已接单和配送中，核销成功后进入已送达。应用在同一事务内锁定订单及相关配送人员，确认状态后更新订单或生成任务。数据库对状态变更进行校验，并将旧状态、新状态和时间写入日志。

## 验证结果

在独立 MySQL 8.4 测试库运行 Spring Boot，验证了三类并发接单、本人订单分页及身份隔离、物流同站和三站配送、跑腿核销、非法状态拒绝及审计日志。编译使用 JDK 25 并通过 `-Djava.version=25` 覆盖本次验证的编译目标。以小组的数据库 Schema 联调时，需要先执行上面的迁移步骤。

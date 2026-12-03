# 第 5 节 数据库设计与范式分析

系统使用 MySQL InnoDB，物流订单与跑腿订单共享 `delivery_order`。这一设计让两类业务共用下单人、取送地址、费用、骑手和状态信息。仓库以自引用关系表示多级拓扑，物流订单通过当前位置和下一站字段关联仓库。每笔跑腿订单可关联一行专属明细，记录跑腿类别、取件备注和核销信息。

## E-R 图

```mermaid
erDiagram
    APP_USER ||--o{ DELIVERY_ORDER : places
    RIDER o|--o{ DELIVERY_ORDER : assigned_to
    WAREHOUSE o|--o{ WAREHOUSE : parent_of
    WAREHOUSE ||--o{ RIDER : stations
    WAREHOUSE o|--o{ DELIVERY_ORDER : current_position
    WAREHOUSE o|--o{ DELIVERY_ORDER : next_position
    RIDER ||--o{ DISPATCH_RECORD : handles
    WAREHOUSE ||--o{ DISPATCH_RECORD : starts_at
    WAREHOUSE ||--o{ DISPATCH_RECORD : ends_at
    DELIVERY_ORDER ||--o{ ORDER_STATUS_LOG : records
    DELIVERY_ORDER ||--o| ERRAND_ORDER_DETAIL : extends
```

## 关系模式

| 表 | 候选键 | 外键与主要数据 |
| --- | --- | --- |
| `app_user` | `id`、`phone` | 昵称、BCrypt 密码哈希、注册时间 |
| `rider` | `id`、`phone` | `position_id → warehouse.id`，姓名、状态、评分、密码哈希、注册时间 |
| `warehouse` | `id`、`name` | `parent_id → warehouse.id`，级别、经纬度 |
| `delivery_order` | `id` | `user_id → app_user.id`、`rider_id → rider.id`、`current_position` 和 `next_position → warehouse.id`，订单类型、地址、物品、费用、状态、时间与路线快照 |
| `dispatch_record` | `id` | `rider_id → rider.id`、`start_position` 和 `end_position → warehouse.id`，批次订单清单、处理状态及开始和结束时间 |
| `order_status_log` | `id` | `order_id → delivery_order.id`，前后状态与变更时间 |
| `errand_order_detail` | `order_id` | `order_id → delivery_order.id`，跑腿类型、取件备注、核销码哈希及核销时间 |

订单未分配骑手时，`rider_id` 为 `NULL`。数据库用外键保障关联对象存在。跑腿明细的主键同时是订单外键，每笔订单至多有一行明细。只有跑腿单可写入明细的规则由业务写入层负责。

## 范式分析

`app_user` 和 `rider` 中，ID 和手机号分别构成候选键，其他属性依赖账号本身。骑手表仅保存仓库外键，仓库名称和地址坐标独立存放在 `warehouse`。同样，状态日志只记录订单外键以及该次变更的信息，跑腿明细由 `order_id` 决定。这些关系在当前业务依赖下达到 3NF，避免了经由外键重复存储被引用实体的非键属性。

订单中的 `route` 和 `nf_route` 是以字符串保存的路线快照。它们与当前位置、下一站存在业务层面的一致性要求，由调度事务维护。`dispatch_record.orders` 用逗号分隔的订单 ID 支持已有批量派送接口，因此订单成员关系缺少逐项外键约束。两处均采用了兼容现有查询和派送逻辑的冗余设计，整库不能宣称严格满足 3NF。后续可将路线步骤拆成以订单 ID 和步序为键的关联表，将派送批次与订单的多对多关系拆成以派送记录 ID 和订单 ID 为键的关系表。

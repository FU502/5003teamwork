# 第 5 节 数据库设计与范式分析

系统使用 MySQL InnoDB。物流与跑腿共用 `delivery_order`，用 `business_type` 的 `0` 和 `1` 区分业务。物流订单关联起终仓，末端快递任务和干线派送记录分别反映两种运力。跑腿订单直接保存取送地址，使用订单中的跑腿类型、取件备注与核销码字段。状态触发器和业务更新在同一事务中写入 `order_status_log`。

## E-R 图

```mermaid
erDiagram
    APP_USER ||--o{ DELIVERY_ORDER : places
    RIDER o|--o{ DELIVERY_ORDER : assigned_to
    WAREHOUSE o|--o{ WAREHOUSE : parent_of
    WAREHOUSE ||--o{ RIDER : stations
    WAREHOUSE ||--o{ COURIER : serves_from
    WAREHOUSE o|--o{ DELIVERY_ORDER : pickup_station
    WAREHOUSE o|--o{ DELIVERY_ORDER : delivery_station
    WAREHOUSE o|--o{ DELIVERY_ORDER : current_station
    WAREHOUSE o|--o{ DELIVERY_ORDER : next_station
    RIDER ||--o{ DISPATCH_RECORD : transports
    WAREHOUSE ||--o{ DISPATCH_RECORD : starts_at
    WAREHOUSE ||--o{ DISPATCH_RECORD : ends_at
    COURIER ||--o{ COURIER_TASK : handles
    DELIVERY_ORDER ||--o{ COURIER_TASK : requires
    DELIVERY_ORDER ||--o{ ORDER_STATUS_LOG : records
```

## 关系模式

| 表 | 候选键 | 外键与主要数据 |
| --- | --- | --- |
| `app_user` | `id`、`phone` | 昵称、BCrypt 密码哈希、注册时间 |
| `rider` | `id`、`phone` | `position_id → warehouse.id`，状态、评分和认证信息 |
| `courier` | `id`、`phone` | `station_id → warehouse.id`，当前位置、状态、评分和认证信息 |
| `warehouse` | `id`、`name` | `parent_id → warehouse.id`，级别、经纬度 |
| `delivery_order` | `id` | 下单用户、可空骑手和四个可空站点外键，另有业务类型、地址坐标、物品、费用、状态、时间、路线快照和跑腿字段 |
| `dispatch_record` | `id` | 骑手、起终站点外键，另有批次订单清单、状态和时间 |
| `courier_task` | `id` | `order_id → delivery_order.id`、`courier_id → courier.id`，任务类型、起终地址快照、状态和时间 |
| `order_status_log` | `id` | `order_id → delivery_order.id`，`from_status`、`to_status`、变更时间 |

未赋予干线或跑腿骑手的订单以 `NULL` 表示。订单、站点、配送账号与任务之间使用外键约束。触发器在非法初始状态或非法状态转换时回滚该语句，按日志 ID 可重现单笔订单的状态序列。

## 范式分析

用户、骑手和快递员的 ID 及手机号分别构成各自表的候选键，姓名、认证信息和状态等属性依赖账号。仓库级别与经纬度由仓库实体保存。状态日志记录单次事件，任务表记录单次上门服务，相关属性依赖各自的主键。这些关系在所列业务依赖下符合 3NF。

订单同时保存了物流关联站点和站点名称快照，便于历史显示，仓库改名后仍能看到下单时的名称。路线与剩余路线采用字符串保存，和当前及下一站之间由业务事务维护一致。干线批次的 `orders` 含逗号分隔的订单 ID 清单，无法逐项设置外键。因此整个实现没有完全规范化。若进一步拆分，可用带步序的订单路线表和派送批次与订单关联表替换字符串清单。

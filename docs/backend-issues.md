# 后端问题复核（针对 `main @ c09ec34`，成员1 合并 database-auth 之后）

我在 `28c9aee`、`7f74006` 两轮里提过的问题，现在大部分已被修掉。下面是当前状态。

## 一、状态总览

| # | 问题 | 状态 |
|---|---|---|
| 1 | 没有基础建表 SQL，`ddl-auto=none` 无法启动 | ✅ 已修复：`db/schema.sql` + `db/init.sql` |
| 2 | JWT 名存实亡（`permitAll("/api/**")`） | ✅ 已修复：按角色鉴权 |
| 3 | `nextPosition` 赋值错误导致多送一趟 | ✅ 已修复：`3-1-4` 两跳可达终端 |
| 4 | 「我的任务」没有历史 | ⚠️ 仍存在 |
| 5 | `takeDelivery` 起点地址判断写反 | ⚠️ 仍存在 |
| 6 | 双业务线在代码里没区别 | ✅ 已修复：跑腿独立状态机 |
| 7 | 有核销码表没有核销码代码 | ✅ 已修复：`verify_code` + 常量时间比较 |
| 8 | 公开仓库明文数据库密码 | ✅ 已修复：改为 `DB_URL`/`DB_USER`/`DB_PASSWORD` 环境变量 |
| 9 | **环境兼容**：MariaDB 不支持 `FOR UPDATE OF` | ⚠️ 仍存在（仅影响 MariaDB） |
| 10 | `/api/Manager/AddWareHouse` 匿名可写 | ✅ 已修复：`denyAll()` |

## 二、仍需要处理

### 1) 「我的任务」没有历史（P1）

```java
public List<CourierTask> getMyTasks(Long courierId) {
    return courierTaskRepo.findByCourierIdAndStatus(courierId, "DISPATCHED");
}
```

任务一完成就从列表消失，前端无法展示「已完成记录」，演示视频里缺少「完成后的凭证」。
建议加 `status=all` 参数或新接口，按 `created_at` 倒序返回。

### 2) `takeDelivery` 起点地址判断写反（P2）

`CourierService.java:160`：

```java
task.setFromAddress(order.getDeliveryRealAddress() != null
        ? findWarehouseName(order.getDeliveryWarehouseId()) : "");
```

条件判断「真实地址是否为空」，取值却是「仓库名」；真实地址为空时起点变成空字符串。
建议改成判断 `order.getDeliveryWarehouseId() != null`。

### 3) MariaDB 兼容性（P1，仅影响本地开发）

成员2 用 `@Lock(PESSIMISTIC_WRITE)` + JPQL 实现行锁，连接串是 `jdbc:mysql://`，
Hibernate 因此按 MySQL 8 方言生成：

```sql
select ... from rider r1_0 where r1_0.id=? for update of r1_0
```

`FOR UPDATE OF` 是 MySQL 8 语法，**MariaDB 10.x 不支持**，会直接报语法错误。
团队正式环境是 MySQL 8.4 不受影响；本地若用 XAMPP 的 MariaDB，启动时加：

```bash
./mvnw spring-boot:run -Dspring-boot.run.arguments="--spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.MariaDBDialect"
```

加完之后成员1 的 `db/smoke_workflows.py` 在 MariaDB 上也全部通过（我实测过）。

## 三、给前端/联调方的两个提醒

1. **登录失败返回 401**（不是 400），且消息统一为「手机号或密码错误」。
   前端拦截器必须区分「登录接口的 401」和「受保护接口的 401」，
   否则输错密码会被当成「登录失效」直接跳转。
2. **注册校验变严**：手机号需匹配 `[+]?[0-9]{6,19}`，密码不能为空且 ≤72 字节，
   名称 ≤50 字符；手机号重复返回 **409** 而不是 400。

## 四、已验证通过的部分（可写进报告）

- **鉴权**：JWT 携带 `sub`（账号 id）与 `role`；`OrderActor.require/requireOwner` 做角色与归属校验，
  跨账号操作 403，仓库写接口 `denyAll`。
- **并发**：接单走 `SELECT ... FOR UPDATE` 行锁，批量接单按订单 id 排序加锁避免死锁，
  重复接单/状态冲突返回 409。
- **状态机**：两个触发器校验初始状态与每一次跳转，并写入 `order_status_log`。
  种子库 500 单产生了 1475 条日志。
- **路线**：`nextPosition` 修复后多站订单每跳只走一段，到终点自动转 `WAITING_DELIVERY_COURIER`。
- **跑腿**：`ERRAND_PENDING → ERRAND_ACCEPTED → ERRAND_IN_TRANSIT → DELIVERED`，
  4 位核销码常量时间比较，`@JsonIgnore` 防止码泄漏。
- **测试**：`db/smoke_workflows.py` 覆盖三角色、权限隔离、跨站物流与跑腿核销，实测通过。

# 后端问题复核（针对 `main @ 7f74006`，成员2 合并 order-workflow 之后）

上一轮我在 `28c9aee` 上提了 7 条问题，成员2 的更新修掉了其中 3 条，另新增 2 条与环境相关的注意事项。
下面是逐条复核结果。

## 一、状态总览

| # | 问题 | 状态 |
|---|---|---|
| 1 | 没有基础建表 SQL，`ddl-auto=none` 无法启动 | **仍存在**（main 只有迁移脚本，没有 base schema） |
| 2 | JWT 名存实亡（`permitAll("/api/**")`） | ✅ 已修复：按角色鉴权，`/api/courier/**` 限 `COURIER` |
| 3 | `nextPosition` 赋值错误导致多送一趟 | ✅ 已修复：`3-1-4` 现在两跳可达终端 |
| 4 | 「我的任务」没有历史 | **仍存在**：只查 `DISPATCHED` |
| 5 | `takeDelivery` 起点地址判断写反 | **仍存在**：`CourierService.java:160` |
| 6 | 双业务线在代码里没区别 | ✅ 已修复：跑腿单独立状态机 + 独立接口 |
| 7 | 有核销码表没有核销码代码 | ✅ 已修复：`verify_code` + 常量时间校验 + `@JsonIgnore` |
| 8 | 公开仓库明文数据库密码 | **仍存在**：`application.properties` 里 `root/123456` |
| 9 | **新增**：Hibernate 生成 `FOR UPDATE OF`，MariaDB 不支持 | 见下文 |
| 10 | **新增**：`/api/Manager/AddWareHouse` 仍然公开可写 | 见下文 |

## 二、仍需要处理的问题

### 1) 基础建表 SQL 仍然缺失（P0）

main 里新增的 `sql/order-workflow.sql` 是一个**迁移脚本**，开头就写着
"Apply once, after the team's base schema"。也就是说它假设你已经有一个建好的库，
但仓库里没有任何地方定义那个 base schema。

我在 `db/schema.sql` 里补了一份合并版（含 `courier`、`courier_task`、跑腿字段和两个触发器），
可以直接：

```bash
mysql -u root test < db/schema.sql
mysql -u root test < db/seed.sql
```

合并进 main 后，新成员拉代码就能跑起来。

### 2) 「我的任务」没有历史（P1）

```java
public List<CourierTask> getMyTasks(Long courierId) {
    return courierTaskRepo.findByCourierIdAndStatus(courierId, "DISPATCHED");
}
```

任务一完成就从列表消失，视频里无法展示「已完成记录」。
建议加 `status=all` 参数或新接口，按 `created_at` 倒序返回。

### 3) `takeDelivery` 起点地址判断写反（P2）

`CourierService.java:160`：

```java
task.setFromAddress(order.getDeliveryRealAddress() != null
        ? findWarehouseName(order.getDeliveryWarehouseId()) : "");
```

条件判断「真实地址是否为空」，取值却是「仓库名」。真实地址为空时起点变成空字符串。
建议改成判断 `order.getDeliveryWarehouseId() != null`。

### 4) 明文数据库密码（P3）

公开仓库里 `root/123456`。建议 `${DB_PASSWORD:}` 或 `application-local.properties`（已在 `.gitignore`）。

### 5) `/api/Manager/AddWareHouse` 公开可写（P2，新增）

`SecurityConfig` 仍然 `permitAll` 了 `/api/**`，只有 `courier` 和 `orders` 单独收紧。
结果是任何人都能匿名新增站点，而站点拓扑直接决定路线与费用。
建议把 `/api/Manager/**` 收到管理员角色下（当前没有管理员角色，可先要求登录）。

## 三、新增的环境兼容性问题（P1）

### MariaDB 不支持 `FOR UPDATE OF`

成员2 的新代码用 `@Lock(PESSIMISTIC_WRITE)` + JPQL 实现行锁：

```java
@Lock(LockModeType.PESSIMISTIC_WRITE)
@Query("select e from Rider e where e.id = :id")
Optional<Rider> findByIdForUpdate(@Param("id") Long id);
```

连接串是 `jdbc:mysql://`，Hibernate 因此选择 MySQL 方言，生成：

```sql
select ... from rider r1_0 where r1_0.id=? for update of r1_0
```

`FOR UPDATE OF` 是 MySQL 8 语法，**MariaDB 10.x 不支持**，会直接报语法错误：

```
JDBC exception executing SQL [... for update of r1_0]
```

成员2 是在 MySQL 8.4 上验证的，所以没暴露。团队若统一用 MySQL 8.4 没问题；
若本地用 XAMPP 的 MariaDB，启动时加一个方言覆盖即可：

```bash
./mvnw spring-boot:run -Dspring-boot.run.arguments="--spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.MariaDBDialect"
```

加了之后 `select ... for update`（无 `of`）在 MariaDB 上正常工作，我在本机跑通了完整的
物流链路与跑腿核销链路。

**建议**：把这一点写进 README 的「本地环境」小节，避免下一个人踩。

## 四、已经修好的部分（可写进报告）

- **鉴权**：JWT 带 `sub`（账号 id）与 `role`，`OrderActor.require/requireOwner` 做角色与归属校验；
  跨账号操作返回 403。
- **并发**：接单走 `SELECT ... FOR UPDATE` 行锁，批量接单按订单 id 排序加锁避免死锁；
  重复接单/状态冲突返回 409。
- **状态机**：两个 MySQL 触发器校验初始状态与每一次跳转，并写入 `order_status_log`。
  实测物流单 9 条日志、跑腿单 4 条日志，链路完整。
- **路线**：`nextPosition` 修复后 `3-1-4` 两跳到达，末端自动转 `WAITING_DELIVERY_COURIER`。
- **跑腿**：独立状态机 `ERRAND_PENDING → ERRAND_ACCEPTED → ERRAND_IN_TRANSIT → DELIVERED`，
  4 位核销码常量时间比较，仅下单用户可读到码。
- **分页**：用户订单与跑腿单都有 `{items,page,pageSize,hasMore}` 分页。

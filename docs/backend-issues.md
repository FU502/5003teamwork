# 后端问题清单（联调时发现）

对 `main @ 28c9aee` 逐行核对后整理。按严重程度排序，附证据与建议改法。

---

## P0-1 数据库无法从零创建

`application.properties` 是 `spring.jpa.hibernate.ddl-auto=none`，但 main 分支没有任何 `.sql`。
新成员拉下代码启动即报 `Table 'test.courier' doesn't exist`。

**现状**：已由 `db/schema.sql` + `db/seed.sql` 补上（见 `db/README.md`）。
**待办**：合并进 main，并把账号/站点初始化写进 README。

---

## P0-2 JWT 鉴权实际已失效

`configure/SecurityConfig.java`：

```java
.requestMatchers("/api/**", "/api/login/**", "/api/register/**", "/api/courier/**", "/error").permitAll()
```

`/api/**` 一行把全部接口放开了，带不带 token 都能访问。报告里写「JWT 鉴权」、答辩现场一测就穿。

**建议**：

```java
.requestMatchers("/api/login/**", "/api/register/**", "/error").permitAll()
// 调试期可临时放行 /api/courier/**
.anyRequest().authenticated()
```

同时 `JwtAuthenticationFilter` 只把手机号放进 principal，**没有角色**，
建议在 token 里加 `role` claim，避免「用户 token 能调骑手接口」。

---

## P1-1 干线 `nextPosition` 赋值错误，导致多送一趟

`service/OrderService.java` `deliverBatch()`：

```java
StringBuilder newNfRoute = new StringBuilder();
for (int i = 1; i < routeNodes.length; i++) { ... }
order.setNfRoute(newNfRoute.toString());
order.setCurrentPosition(order.getNextPosition());
order.setNextPosition(Long.parseLong(newNfRoute.toString().split("-")[0])); // ← 这里
```

`newNfRoute` 的第一段就是**新的当前位置**，所以 `nextPosition` 被赋成了和 `currentPosition` 相同的值。
后果：一段 `3-1-4` 的路线需要骑手送 **3 次**（3→1、1→1、1→4），观察到的数据：

```
送完第一段: current=1, next=1, nf_route="1-4"   ← next 应该是 4
送完第二段: current=1, next=4, nf_route="4"     ← current 应该是 4
送完第三段: WAITING_DELIVERY_COURIER
```

**建议改法**（替换 `else` 分支里的两行）：

```java
String[] remaining = newNfRoute.toString().split("-");
order.setCurrentPosition(order.getNextPosition());
if (remaining.length > 1) {
    order.setNextPosition(Long.parseLong(remaining[1]));
    order.setStatus("PENDING");
    order.setRiderId(-1L);
} else {
    order.setNextPosition(null);
    order.setStatus("WAITING_DELIVERY_COURIER");
    order.setCurrentPosition(order.getDeliveryWarehouseId());
}
```

---

## P1-2 「我的任务」没有历史

`CourierService.getMyTasks()` 固定查 `status = DISPATCHED`，任务一完成就从列表消失，
演示视频里想看「已完成记录」没有数据。

**建议**：加一个可选参数或新接口 `GET /api/courier/{id}/tasks?status=all`，按 `created_at` 倒序返回。

---

## P2-1 `takeDelivery` 的起点地址判断写反了

```java
task.setFromAddress(order.getDeliveryRealAddress() != null
        ? findWarehouseName(order.getDeliveryWarehouseId()) : "");
```

条件判断的是「真实地址是否为空」，取值却是「仓库名」。真实地址为空时起点会变成空字符串。

**建议**：

```java
task.setFromAddress(order.getDeliveryWarehouseId() != null
        ? findWarehouseName(order.getDeliveryWarehouseId()) : "");
```

---

## P2-2 两条业务线在代码里没有区别

`businessType` 只是存了 `"0"/"1"`，Courier / Rider 的全部逻辑对所有订单一视同仁，
「物流」和「跑腿」跑的是同一条流程，只在数据库里留了个标记。
另外项目计划里「跑腿费按距离阶梯计费」「平衡接单率与收益」都没有实现。

**建议**：至少在费用与 SLA 上区分（跑腿按距离/时段计价，物流按重量+站段），
否则答辩被问「双业务线差在哪」很难答。

---

## P2-3 有核销码的表，没有核销码的代码

`member1/database-auth` 的 `errand_order_detail.verification_code_hash` 已经设计好了，
但 main 上没有任何 Java 代码读写它，`complete-delivery` 直接改状态就结束。

**建议**：若保留核销码功能，加 `POST /api/courier/task/{id}/verify`，校验 4 位码后再置 `DELIVERED`；
若不做，就在报告里明确说明这是设计但未实现的扩展点，避免「说做了却没有」。

---

## P3 公开仓库里的明文数据库密码

`application.properties` 提交了 `root / 123456`，且仓库是 public。

**建议**：改成 `${DB_PASSWORD:}` 占位并用环境变量注入，或至少换成 `application-local.properties`（已在 `.gitignore`）。

# frontend-courier · 骑手端（跑腿 + 物流末端）

SDSC5003 小组项目「智能物流与同城跑腿平台」的**骑手端**（成员5）。
一个 App 覆盖两条业务线：

| 身份 | 业务线 | 做什么 |
|---|---|---|
| **跑腿骑手**（RIDER） | 跑腿单 | 接单 → 确认取货 → 输入用户提供的 4 位核销码送达 |
| **末端跑腿员**（COURIER） | 物流单 | 上门取件送到站点、从站点送货到家 |

干线接力（站点 ↔ 站点）由 Rider 在后台完成，不在本 App 的展示范围内。

## 技术栈

| 层 | 选型 |
|---|---|
| 框架 | Vue 3.5（`<script setup>` + TypeScript） |
| 构建 | Vite 7 |
| UI | Element Plus 2.14 |
| 路由 | Vue Router 4（history 模式 + 角色守卫） |
| 请求 | Axios（注入 JWT、统一错误提示、401 自动登出） |
| 测试 | Playwright（复用本机 Edge，无需下载浏览器） |

## 目录结构

```
frontend-courier/
├── src/
│   ├── api/
│   │   ├── http.ts          # Axios 实例 + 拦截器
│   │   ├── courier.ts       # 登录 + 物流末端接口
│   │   └── errands.ts       # 跑腿单接口（列表/接单/取货/核销）
│   ├── components/          # ErrandCard / OrderCard / TaskCard / StatusTag
│   ├── layouts/AppLayout.vue# 按角色切换底部导航
│   ├── mock/adapter.ts      # 离线演示模式
│   ├── router/index.ts      # 路由 + 角色守卫
│   ├── stores/auth.ts       # 登录态（token/role/accountId）
│   ├── utils/status.ts      # 11 态订单映射、跑腿类型、格式化
│   ├── views/               # Login / ErrandHall / ErrandMine / Hall / Tasks
│   └── types/index.ts       # 与 Java 实体对齐的类型
├── e2e/                     # 4 条 Playwright 用例 + 真实接口造数
└── playwright.config.ts
```

## 快速开始

### 1. 建库（只需一次）

```bash
mysql -u root test < ../db/schema.sql
mysql -u root test < ../db/seed.sql
```

### 2. 注册演示账号

账号不写死密码哈希，一律走注册接口：

```bash
# 跑腿骑手（position 必须是站点名）
curl -X POST http://localhost:8080/api/register/RiderRegister \
  -H "Content-Type: application/json" \
  -d '{"phone":"13700137000","password":"123456","name":"Rider-ZhongHuan","position":"中环站"}'

# 末端跑腿员
curl -X POST http://localhost:8080/api/register/CourierRegister \
  -H "Content-Type: application/json" \
  -d '{"phone":"13900139002","password":"123456","name":"Courier-ZhongHuan","position":"中环站"}'
```

### 3. 启动后端

```bash
cd ..
./mvnw spring-boot:run
```

> **本机用 XAMPP 的 MariaDB 时**，需要额外指定方言，否则 Hibernate 会生成 MariaDB 不支持的
> `FOR UPDATE OF`：
>
> ```bash
> ./mvnw spring-boot:run -Dspring-boot.run.arguments="--spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.MariaDBDialect"
> ```
>
> 团队正式环境是 MySQL 8.4，不需要这个参数。

### 4. 启动前端

```bash
cd frontend-courier
npm install
npm run dev                # http://localhost:5173
```

### 5. 演示账号（密码均为 123456）

| 身份 | 手机号 | 绑定站点 |
|---|---|---|
| 跑腿骑手 | 13700137000 | 中环站 |
| 跑腿骑手 | 13700137001 | 九龙枢纽 |
| 跑腿骑手 | 13700137002 | 港岛枢纽 |
| 末端跑腿员 | 13900139002 | 中环站 |
| 末端跑腿员 | 13900139003 | 铜锣湾站 |
| 用户 | 13800138000 | — |

## 页面与流程

| 页面 | 路由 | 说明 |
|---|---|---|
| 登录 | `/login` | 跑腿骑手 / 末端跑腿员 双身份切换 |
| 跑腿大厅 | `/errands` | 待接跑腿单，接单前二次确认 |
| 我的跑腿单 | `/errands/mine` | 确认取货、输入 4 位核销码送达 |
| 接单大厅 | `/hall` | 物流末端：待取件 / 待送货 双 Tab |
| 我的任务 | `/tasks` | 物流末端任务，完成取件/送达 |

角色守卫写在 `router/index.ts`：跑腿骑手访问 `/hall` 会被送回 `/errands`，反之亦然。

## 离线演示模式（无后端）

```bash
# .env.development 里把 VITE_USE_MOCK 改成 true
npm run dev
```

`src/mock/adapter.ts` 用内存状态机模拟了两条线，登录、接单、取货、核销都能点。
**注意**：mock 会跳过干线接力，且核销码只校验「4 位数字」，不校验真实值。

## 测试

```bash
# 后端与数据库需先启动
npx playwright test
```

| 用例 | 覆盖 |
|---|---|
| `pickup.spec.ts` | 物流：取件大厅 → 接取件单 → 完成取件 |
| `delivery.spec.ts` | 物流：待送货 Tab → 接送货单 → 确认送达（含干线接力造数） |
| `errand.spec.ts` | 跑腿：接单 → 确认取货 → 核销码送达；错误核销码被拒绝 |

截图输出到 `e2e/__screenshots__/`。

## 本机构建的两个坑（非代码问题）

1. Windows 应用控制策略拦截 Rollup 原生二进制 → `package.json` 用 overrides 换成
   `@rollup/wasm-node`。
2. esbuild 在 `%TEMP%` 下建临时文件被拒绝 → 构建/测试前 `$env:TEMP = "$PWD\.localtmp"`。

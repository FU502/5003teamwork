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
├── e2e/                     # 8 条 Playwright 用例 + 动态造数
└── playwright.config.ts
```

## 快速开始

### 1. 建库（与后端 README 一致）

```bash
mysql -u root -p -e "CREATE DATABASE teamwork CHARACTER SET utf8mb4"
mysql --default-character-set=utf8mb4 -u root -p teamwork < ../db/init.sql
python ../db/generate_seed.py --orders 500 --output ../seed.sql
mysql --default-character-set=utf8mb4 -u root -p teamwork < ../seed.sql
```

### 2. 启动后端

```bash
cd ..
export DB_URL=jdbc:mysql://localhost:3306/teamwork
export DB_USER=root
export DB_PASSWORD=你的密码
./mvnw spring-boot:run
```

> **本机用 XAMPP 的 MariaDB 时**，需要额外指定方言，否则 Hibernate 会生成 MariaDB 不支持的
> `FOR UPDATE OF`：
>
> ```bash
> ./mvnw spring-boot:run -Dspring-boot.run.arguments="--spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.MariaDBDialect"
> ```

### 3. 启动前端

```bash
npm install
npm run dev                # http://localhost:5173
```

### 4. 演示账号（来自 `db/generate_seed.py`）

| 身份 | 手机号 | 密码 |
|---|---|---|
| 普通用户 | 19000000001 | `Demo5003!` |
| 干线骑手 | 19001000001 | `Demo5003!` |
| 末端快递员 | 19002000002 | `Demo5003!` |

骑手/快递员账号按 `19001xxxxxxx` / `19002xxxxxxx` 批量生成，绑定站点见 `db/README.md`。

## 页面与流程

| 页面 | 路由 | 说明 |
|---|---|---|
| 登录 / 注册 | `/login` | 跑腿骑手 / 末端跑腿员 双身份；注册页用一个下拉框在「Errand Rider / Last-mile Courier」间切换，并选择所属站点 |
| 跑腿大厅 | `/errands` | 待接跑腿单，接单前二次确认 |
| 我的跑腿单 | `/errands/mine` | 确认取货、输入 4 位核销码送达 |
| 干线接力 | `/trunk` | 选下一站 → 勾选同路线订单 → 批量接单 → 到站确认交接 |
| 接单大厅 | `/hall` | 物流末端：待取件 / 待送货 双 Tab |
| 我的任务 | `/tasks` | 物流末端任务，完成取件/送达 |

注册走 `POST /api/register/RiderRegister` 或 `POST /api/register/CourierRegister`，
站点下拉的选项来自 `GET /api/warehouse/getWarehouse`（公开接口）。

角色守卫写在 `router/index.ts`：跑腿骑手访问 `/hall` 会被送回 `/errands`，反之亦然。

## 错误处理约定

- 后端登录失败返回 **401**，与「token 过期」同码。拦截器按请求 URL 区分：
  登录接口的 401 只弹「手机号或密码错误」，不清登录态、不跳转。
- 400 / 403 / 409 直接展示后端 `message`（如「核销码错误」「订单当前状态不允许该操作」）。
- 其余状态统一提示「服务异常」。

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

用例会**自建账号与订单**（不依赖种子数据里的 id 或站点名），因此可以在任意已初始化的库上跑：

| 用例 | 覆盖 |
|---|---|
| `pickup.spec.ts` | 物流：取件大厅 → 接取件单 → 完成取件；错误密码留在登录页 |
| `delivery.spec.ts` | 物流：待送货 Tab → 接送货单 → 确认送达（自动走完干线接力造数） |
| `errand.spec.ts` | 跑腿：接单 → 确认取货 → 核销码送达；错误核销码被拒绝 |
| `register.spec.ts` | 注册新骑手 → 自动回填登录 → 登录成功；重复手机号返回 409 提示 |
| `trunk.spec.ts` | 干线：选下一站 → 勾选订单 → 批量接单 → 到站确认交接 |

共 8 条用例。

截图输出到 `e2e/__screenshots__/`（已 gitignore，报告用图在 `docs/screenshots/`）。

## 本机构建的两个坑（非代码问题）

1. Windows 应用控制策略拦截 Rollup 原生二进制 → `package.json` 用 overrides 换成
   `@rollup/wasm-node`。
2. esbuild 在 `%TEMP%` 下建临时文件被拒绝 → 构建/测试前 `$env:TEMP = "$PWD\.localtmp"`。

# frontend-courier · 跑腿骑手端

SDSC5003 小组项目「智能物流与同城跑腿平台」的**末端配送骑手端**（成员5）。
骑手在这里完成「上门取件 → 交到站点」和「站点出发 → 送货到家」两段工作，干线接力由 Rider（骑手）在后台完成。

## 技术栈

| 层 | 选型 |
|---|---|
| 框架 | Vue 3.5（`<script setup>` + TypeScript） |
| 构建 | Vite 7 |
| UI | Element Plus 2.14 |
| 路由 | Vue Router 4（history 模式 + 登录守卫） |
| 请求 | Axios（全局拦截器：注入 JWT、统一错误提示、401 自动登出） |
| 测试 | Playwright（复用本机 Edge，无需下载浏览器） |

## 目录结构

```
frontend-courier/
├── src/
│   ├── api/
│   │   ├── http.ts          # Axios 实例 + 请求/响应拦截器
│   │   └── courier.ts       # 跑腿端 9 个接口封装
│   ├── components/          # OrderCard / TaskCard / StatusTag
│   ├── layouts/AppLayout.vue# 顶部信息 + 底部双 Tab
│   ├── mock/adapter.ts      # 离线演示模式（无后端也能点完整流程）
│   ├── router/index.ts      # 路由与登录守卫
│   ├── stores/auth.ts       # 登录态（localStorage 持久化）
│   ├── utils/status.ts      # 8 态订单 / 任务类型 / 金额时间格式化
│   ├── views/               # LoginView / HallView / TasksView
│   └── types/index.ts       # 与 Java 实体对齐的类型
├── e2e/                     # Playwright 用例 + 真实接口造数
└── playwright.config.ts
```

## 快速开始

### 1. 准备数据库（只需一次）

```bash
mysql -u root test < ../db/schema.sql
mysql -u root test < ../db/seed.sql
```

### 2. 创建演示账号

账号不写死在 SQL 里，走注册接口生成 BCrypt 密码：

```bash
curl -X POST http://localhost:8080/api/register/CourierRegister \
  -H "Content-Type: application/json" \
  -d '{"phone":"13900139002","password":"123456","name":"Courier2","position":"中环站"}'
```

至少给 `中环站`、`铜锣湾站` 各建一个。演示账号见下表。

### 3. 启动后端

```bash
cd ..                      # 回到仓库根目录
./mvnw spring-boot:run     # 需要 JDK 27（pom.xml 里 java.version=27）
```

### 4. 启动前端

```bash
cd frontend-courier
npm install
npm run dev                # http://localhost:5173
```

### 5. 演示账号

| 站点 | 手机号 | 密码 | 用途 |
|---|---|---|---|
| 中环站 | 13900139002 | 123456 | 待取件（客户家 → 中环站） |
| 铜锣湾站 | 13900139003 | 123456 | 待送货（铜锣湾站 → 客户家） |
| 港岛枢纽 | 13900139000 | 123456 | 陆地枢纽站点 |

## 离线演示模式（无后端）

```bash
# .env.development 里把 VITE_USE_MOCK 改成 true
npm run dev
```

`src/mock/adapter.ts` 用内存状态机模拟了全部接口，登录、接单、完成取件、接送货、送达都能点。
**注意**：mock 会跳过干线接力，取件完成后订单直接出现在本终端的「待送货」，仅用于演示与截图。

## 页面与流程

| 页面 | 路由 | 说明 |
|---|---|---|
| 登录 | `/login` | 三角色中的跑腿员登录，附演示账号一键填充 |
| 接单大厅 | `/hall` | 「待取件 / 待送货」双 Tab，按骑手所属站点过滤，接单前二次确认 |
| 我的任务 | `/tasks` | 进行中任务，完成取件/确认送达，20 秒自动刷新 |

订单状态在 UI 上的映射（8 态）写在 `src/utils/status.ts`，骑手端实际只操作其中 4 个：
`WAITING_PICKUP_COURIER → PICKING_UP`、`WAITING_DELIVERY_COURIER → DELIVERING`。

## 测试

```bash
# 后端与数据库需先启动
npx playwright test
```

覆盖：登录取 token、大厅渲染、接单、完成取件、待送货 Tab、确认送达、错误密码提示。
截图输出到 `e2e/__screenshots__/`。

## 已知构建限制（本机环境）

本机启用了 Windows 应用控制策略，会拦截 Rollup 的原生二进制 `rollup.win32-x64-msvc.node`。
`package.json` 里用 overrides 换成了官方 WebAssembly 版本：

```json
"overrides": { "rollup": "npm:@rollup/wasm-node@^4.0.0" }
```

另外 esbuild 在 `%TEMP%` 下建临时文件会被拒绝，构建/启动前需要把 `TEMP` 指到项目内：

```powershell
$env:TEMP = "$PWD\.localtmp"; $env:TMP = $env:TEMP
```

这两条只影响本机，其他机器直接 `npm install && npm run dev` 即可。

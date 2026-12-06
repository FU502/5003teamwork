# frontend-courier · 骑手端

同城物流与跑腿平台的骑手端，覆盖两类账号：

| 身份 | 业务线 | 工作内容 |
|---|---|---|
| **RIDER** | 跑腿单 | 接单 → 确认取货 → 输入用户提供的 4 位核销码送达 |
| **RIDER** | 物流干线 | 选择下一站 → 批量接同路线订单 → 到站确认交接 |
| **COURIER** | 物流末端 | 上门取件送到站点、从站点送货到家 |

## 技术栈

| 层 | 选型 |
|---|---|
| 框架 | Vue 3.5（`<script setup>` + TypeScript） |
| 构建 | Vite 7 |
| UI | Element Plus 2.14 |
| 路由 | Vue Router 4（history 模式 + 角色守卫） |
| 请求 | Axios（注入 JWT、统一错误处理、401 自动登出） |
| 测试 | Playwright（复用本机 Edge） |

## 目录结构

```
frontend-courier/
├── src/
│   ├── api/
│   │   ├── http.ts          # Axios 实例与拦截器
│   │   ├── accounts.ts      # 登录、注册、站点列表
│   │   ├── courier.ts       # 物流末端接口
│   │   ├── errands.ts       # 跑腿单接口
│   │   └── trunk.ts         # 干线接力接口
│   ├── components/          # ErrandCard / OrderCard / TaskCard / StatusTag
│   ├── layouts/AppLayout.vue# 按角色切换底部导航
│   ├── mock/adapter.ts      # 离线演示模式
│   ├── router/index.ts      # 路由与角色守卫
│   ├── stores/auth.ts       # 登录态（token / role / accountId）
│   ├── utils/status.ts      # 订单状态、业务类型、格式化
│   ├── views/               # Login / ErrandHall / ErrandMine / Trunk / Hall / Tasks
│   └── types/index.ts       # 与后端实体对齐的类型
├── e2e/                     # 8 条端到端用例
└── playwright.config.ts
```

## 启动

```bash
npm install
npm run dev        # http://localhost:5173
```

后端地址通过 `.env.development` 的 `VITE_API_BASE` 配置，默认 `http://localhost:8080`。

## 演示账号

| 身份 | 手机号 | 密码 |
|---|---|---|
| 跑腿骑手 / 干线骑手 | 19001000001 | `Demo5003!` |
| 末端快递员 | 19002000002 | `Demo5003!` |

账号也可在登录页的 **Register** 标签注册：选择身份、填写手机号与密码、选择所属站点。

## 页面与流程

| 页面 | 路由 | 说明 |
|---|---|---|
| 登录 / 注册 | `/login` | 双身份登录；注册页用下拉框选择身份并绑定站点 |
| 跑腿大厅 | `/errands` | 待接跑腿单，二次确认后接单 |
| 我的跑腿单 | `/errands/mine` | 确认取货、输入 4 位核销码送达 |
| 干线接力 | `/trunk` | 选择下一站、勾选订单、批量接单、到站确认交接；送达后骑手位置更新到下一站，页面自动重新识别 |
| 物流大厅 | `/hall` | 待取件 / 待送货双 Tab |
| 我的任务 | `/tasks` | 物流末端任务，完成取件 / 确认送达 |

角色守卫位于 `router/index.ts`：跑腿骑手访问 `/hall` 会回到 `/errands`，末端快递员访问 `/errands` 会回到 `/hall`。

## 错误处理

- 登录失败返回 401，拦截器按请求地址区分「登录失败」与「登录失效」，不会误跳转；
- 400 / 403 / 409 展示后端返回的具体原因；
- 后端中文提示在拦截器中统一映射为英文；
- 查询「当前干线行程」在无行程时返回 404，前端静默处理，不打扰用户。

## 离线演示模式

```bash
# 将 .env.development 的 VITE_USE_MOCK 改为 true
npm run dev
```

`src/mock/adapter.ts` 用内存状态机模拟登录、跑腿、干线、末端四条流程，便于无后端时演示界面。

## 测试

```bash
npx playwright test     # 需后端与数据库已启动
```

| 用例 | 覆盖 |
|---|---|
| `pickup.spec.ts` | 物流取件大厅 → 接取件单 → 完成取件；错误密码提示 |
| `delivery.spec.ts` | 物流待送货 → 接送货单 → 确认送达 |
| `errand.spec.ts` | 跑腿接单 → 确认取货 → 核销送达；错误核销码被拒绝 |
| `register.spec.ts` | 注册新骑手 → 回填登录 → 登录成功；重复手机号提示 |
| `trunk.spec.ts` | 干线：选下一站 → 勾选订单 → 批量接单 → 到站交接 |

共 8 条用例，截图输出到 `e2e/__screenshots__/`。

## 本机环境说明

- Windows 应用控制策略可能拦截 Rollup 原生二进制，`package.json` 通过 overrides 使用
  `@rollup/wasm-node`；
- esbuild 在部分机器的 `%TEMP%` 下无法创建临时文件，构建或测试前可将 `TEMP` 指向项目内目录。

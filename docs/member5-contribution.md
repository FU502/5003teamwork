# 成员5 交付说明（跑腿骑手端）

> 给 Contribution Statement、报告第 4/5 节和演示视频用。所有结论都有可复现的证据。

## 一、我做了什么

| 交付物 | 位置 | 状态 |
|---|---|---|
| 跑腿骑手端前端（Vue3 + TS） | `frontend-courier/` | 完成 |
| 跑腿单闭环：接单 → 取货 → 4 位核销码送达 | `src/views/ErrandHallView.vue`、`ErrandMineView.vue` | 完成 |
| 物流末端：待取件/待送货大厅、我的任务 | `src/views/HallView.vue`、`TasksView.vue` | 完成 |
| 全局 HTTP 拦截器（注入 JWT、统一错误、401 登出） | `src/api/http.ts` | 完成 |
| 双身份登录、注册与角色路由守卫 | `src/views/LoginView.vue`、`src/api/accounts.ts`、`src/router/index.ts` | 完成 |
| 11 态订单映射与按钮可用性 | `src/utils/status.ts` | 完成 |
| 离线演示模式（无后端可点完整流程） | `src/mock/adapter.ts` | 完成 |
| 完整建库脚本（合并版） | `db/schema.sql`、`db/seed.sql` | 完成 |
| 接口契约文档 | `docs/api-contract.md` | 完成 |
| 后端问题复核 | `docs/backend-issues.md` | 完成 |
| E2E 自动化用例 | `frontend-courier/e2e/` | 7 条全部通过 |

## 二、关键设计

1. **双身份一个 App**：登录页切换「跑腿骑手（RIDER）」/「末端跑腿员（COURIER）」，
   注册页用同一个下拉框选择两种身份之一，并选择所属站点；
   路由守卫按角色隔离两套页面，避免用户用错入口。
2. **核销码闭环**：跑腿单一律由骑手输入 4 位码才能置为 `DELIVERED`，
   错误码返回 400 且订单保持「配送中」；前端用独立弹窗承接，失败不关闭弹窗。
3. **错误处理集中化**：后端返回 `{code,message}`，拦截器统一提示；
   401 清理登录态并跳登录页，403/409 保留后端原文，避免各页面重复写提示。
4. **状态映射表**：8 个物流态 + 3 个跑腿态集中在一处，
   「状态下该显示哪个按钮」只写一遍，页面不出现魔法字符串。

## 三、验证证据

| 项 | 结果 |
|---|---|
| 类型检查 `npm run typecheck` | 通过 |
| 生产构建 `npm run build` | 通过（wasm rollup） |
| E2E | 7 passed：物流取件、物流送达、跑腿核销、错误核销码、错误密码、注册成功、重复手机号 |
| 跑腿全链路 | `ERRAND_PENDING → ERRAND_ACCEPTED → ERRAND_IN_TRANSIT → DELIVERED`，`order_status_log` 4 条 |
| 团队库兼容 | 在成员1 的 `teamwork` 库（500 单种子 + 1475 条日志）上全部通过；`db/smoke_workflows.py` 亦通过 |
| 物流全链路 | 9 条状态日志，`3-1-4` 两跳到达终端 |

截图：`docs/screenshots/`（JPG，登录、跑腿大厅、我的跑腿单、核销弹窗、物流大厅、待送货）。

## 四、演示视频可用的分镜（8–10 分钟）

| 时间 | 内容 |
|---|---|
| 0:00–0:40 | 项目背景与双业务线，说明骑手端职责 |
| 0:40–1:30 | 登录页：双身份切换，说明 JWT 与角色 |
| 1:30–3:00 | 跑腿大厅：订单卡片字段（帮送、取件备注、地址） |
| 3:00–4:30 | 接单 → 我的跑腿单 → 确认取货（状态变化） |
| 4:30–6:00 | 用户给出 4 位核销码 → 输入 → 送达成功；演示一次错误码被拒绝 |
| 6:00–7:30 | 切换末端跑腿员：物流待取件大厅 → 接单 → 完成取件 |
| 7:30–8:30 | phpMyAdmin 展示 `delivery_order` 状态变化与 `order_status_log` 审计记录 |
| 8:30–9:30 | 自动化测试回放（Playwright）与代码结构 |

## 五、给报告撰写人的素材

- **架构描述**：Vue3 单页应用 → Axios 拦截器（JWT/错误）→ Spring MVC → JPA + MySQL 触发器。
- **数据库看点**：8 个索引、两套状态机、`order_status_log` 审计表、跑腿核销码字段。
- **可讲的工程点**：行级锁防并发接单、核销码常量时间比较、角色越权拦截（403）。
- **已知限制**：末端任务无历史列表；`/api/Manager` 仍公开；建库脚本需合并进 main。

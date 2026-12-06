# SDSC5003 小组项目 · 智能物流与同城跑腿平台（Track 1）

一个以 MySQL 为核心的快递/跑腿全栈应用：用户下单后，物流单经过「上门取件 → 平台干线接力 → 末端送货到家」，
跑腿单则由骑手直接接单、取货，并用 4 位核销码完成送达。

> 本 README 由成员5 起草，用于让所有人能把项目跑起来；最终版本由报告/仓库负责人（成员6）整合。

## 目录结构

```
.
├── src/main/java/com/example/_003/   Spring Boot 后端（订单、跑腿、末端、鉴权）
├── db/
│   ├── init.sql                      建库入口：基础表 + 状态迁移 + 触发器
│   ├── schema.sql                    基础建表（由 init.sql 调用）
│   ├── generate_seed.py              造数脚本（500 单演示数据 + 演示账号）
│   ├── smoke_workflows.py            三角色 / 两条业务线的 HTTP 冒烟测试
│   └── README.md                     数据库初始化与认证联调说明
├── sql/order-workflow.sql            状态机迁移（已有库升级用）
├── docs/
│   ├── api-contract.md               全部接口与鉴权矩阵（以代码为准）
│   ├── backend-issues.md             后端问题复核（已修/仍存）
│   ├── database-design.md            成员1 的数据库设计与范式分析
│   ├── member5-contribution.md       成员5 交付说明与视频分镜
│   └── screenshots/                  骑手端界面截图（报告用）
├── frontend-courier/                 骑手端（Vue3）：跑腿单 + 物流末端
├── ORDER_WORKFLOW.md                 成员2 的流程说明
└── pom.xml
```

> 两个前端都已合并到 main：`frontend-logistics/` 是用户端（静态 HTML，需要本地静态服务器），
> `frontend-courier/` 是骑手端（Vue3 + Vite）。

## 环境依赖

| 依赖 | 版本 | 说明 |
|---|---|---|
| JDK | **27** | `pom.xml` 的 `java.version=27`；若本机只有 21，可用 `-Djava.version=21` 覆盖 |
| Maven | 3.10.2 | 用仓库自带 `mvnw`，无需单独安装 |
| MySQL | 8.4（团队环境） | 本机也可用 MariaDB 10.4，见下方方言说明 |
| Python | 3.10+ | 仅用于 `db/generate_seed.py` |
| Node.js | ≥ 20 | 前端构建 |

## 启动步骤

### 1. 建库并导入演示数据

```bash
mysql -u root -p -e "CREATE DATABASE teamwork CHARACTER SET utf8mb4"
mysql --default-character-set=utf8mb4 -u root -p teamwork < db/init.sql

python db/generate_seed.py --orders 500 --output seed.sql
mysql --default-character-set=utf8mb4 -u root -p teamwork < seed.sql
```

`db/init.sql` 会依次执行 `db/schema.sql` 与 `sql/order-workflow.sql`（含状态触发器），
从空库初始化时执行一次即可。

### 2. 启动后端

```bash
export DB_URL=jdbc:mysql://localhost:3306/teamwork
export DB_USER=root
export DB_PASSWORD=你的密码
export APP_JWT_SECRET=$(openssl rand -base64 32)
./mvnw spring-boot:run
```

`application.properties` 的默认值：`DB_URL` 指向 `teamwork`、`DB_USER=root`、`DB_PASSWORD` 为空。

**使用 MariaDB 时**还要指定方言，否则 Hibernate 会生成 MariaDB 不支持的 `FOR UPDATE OF`：

```bash
./mvnw spring-boot:run -Dspring-boot.run.arguments="--spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.MariaDBDialect"
```

### 3. 启动用户端

用户端是纯静态页面，必须通过 HTTP 打开（直接双击 `index.html` 用 `file://` 会受浏览器限制）。

任选一种：

```bash
# 方式 A：Python 自带静态服务器
cd frontend-logistics
python -m http.server 5500
# 打开 http://127.0.0.1:5500/index.html

# 方式 B：VS Code 里右键 frontend-logistics/index.html → Open with Live Server
```

### 4. 启动骑手端

```bash
cd frontend-courier
npm install
npm run dev        # http://localhost:5173
```

### 5. 演示账号

| 身份 | 手机号 | 密码 | 绑定站点 |
|---|---|---|---|
| 普通用户（用户端） | 19000000001 | `Demo5003!` | — |
| 跑腿骑手（骑手端） | 19001000001 | `Demo5003!` | Demo North |
| 末端快递员（骑手端） | 19002000002 | `Demo5003!` | Demo North |

> 用户端登录页只有 **Phone Number** 一个字段，没有「用户名」，直接填上表里的手机号即可。

更多账号由 `db/generate_seed.py` 批量生成（`19001xxxxxxx` 为骑手，`19002xxxxxxx` 为快递员）。

## 测试

```bash
# 后端：单元测试 + HTTP 冒烟（需要已启动的后端与已造数的库）
./mvnw test
python db/smoke_workflows.py --base-url http://127.0.0.1:8080

# 前端：Playwright（需要后端与库已启动）
cd frontend-courier
npx playwright test
```

## 文档索引

| 文档 | 内容 |
|---|---|
| `db/README.md` | 建库、造数、认证联调、演示账号 |
| `docs/api-contract.md` | 接口清单、鉴权矩阵、两套状态机 |
| `docs/database-design.md` | E-R、范式、索引策略 |
| `docs/backend-issues.md` | 后端问题复核与修复建议 |
| `ORDER_WORKFLOW.md` | 订单流程说明（成员2） |

# SDSC5003 小组项目 · 智能物流与同城跑腿平台（Track 1）

一个以 MySQL 为核心的物流与跑腿全栈应用。平台同时承载两条业务线：

- **物流**：用户下单后，快递员上门取件送到站点，干线骑手逐站接力，最后由目的站点的快递员送货到家；
- **跑腿**：骑手点对点直达，取货后凭用户提供的 4 位核销码完成送达。

系统包含用户端、骑手端和 Spring Boot 后端，覆盖下单、接单、取货、接力、核销、送达的完整流程。

## 功能概览

| 模块 | 能力 |
|---|---|
| 用户端 | 注册 / 登录、创建物流或跑腿订单、订单列表与状态追踪、查看跑腿单核销码 |
| 骑手端（RIDER） | 跑腿大厅、我的跑腿单、确认取货、核销送达；干线接力：选下一站、批量接单、到站交接 |
| 骑手端（COURIER） | 物流末端：待取件 / 待送货大厅、完成取件、确认送达 |
| 后端 | JWT 鉴权与角色隔离、订单状态机、数据库触发器审计、并发接单行锁 |

## 目录结构

```
.
├── src/main/java/com/example/_003/   Spring Boot 后端
├── db/
│   ├── init.sql                      建库入口（基础表 + 状态迁移 + 触发器）
│   ├── schema.sql                    基础建表脚本
│   ├── generate_seed.py              演示数据生成（订单 + 演示账号）
│   ├── smoke_workflows.py            三角色 / 两条业务线的 HTTP 冒烟测试
│   └── README.md                     数据库初始化说明
├── sql/order-workflow.sql            状态机迁移脚本（已有库升级用）
├── docs/
│   ├── api-contract.md               接口契约与鉴权矩阵
│   ├── backend-notes.md              后端实现说明
│   ├── database-design.md            数据库设计与范式分析
│   ├── member5-contribution.md       骑手端交付说明与演示分镜
│   └── screenshots/                  骑手端界面截图
├── frontend-courier/                 骑手端（Vue 3 + Vite）
├── frontend-logistics/               用户端（静态 HTML）
├── ORDER_WORKFLOW.md                 订单流程说明
└── pom.xml
```

## 环境依赖

| 依赖 | 版本 | 说明 |
|---|---|---|
| JDK | 27 | `pom.xml` 的 `java.version=27`；JDK 21 可用 `-Djava.version=21` 覆盖 |
| Maven | 3.10.2 | 仓库自带 `mvnw` |
| MySQL | 8.4 | 也可使用 MariaDB 10.4，见后端启动说明 |
| Python | 3.10+ | 生成演示数据 |
| Node.js | ≥ 20 | 骑手端构建 |

## 启动步骤

### 1. 建库并导入演示数据

以下命令在仓库根目录执行（`db/init.sql` 通过相对路径引入其他脚本）。

```bash
mysql -u root -p -e "CREATE DATABASE teamwork CHARACTER SET utf8mb4"
mysql --default-character-set=utf8mb4 -u root -p teamwork < db/init.sql

python db/generate_seed.py --orders 500 --output seed.sql
mysql --default-character-set=utf8mb4 -u root -p teamwork < seed.sql
```

`db/init.sql` 依次执行基础建表与状态迁移，包含订单状态触发器。

### 2. 启动后端

```bash
export DB_URL=jdbc:mysql://localhost:3306/teamwork
export DB_USER=root
export DB_PASSWORD=你的密码
./mvnw spring-boot:run
```

默认配置为 `teamwork` 库、`root` 用户、空密码，可用环境变量覆盖。
使用 MariaDB 时需指定方言：

```bash
./mvnw spring-boot:run -Dspring-boot.run.arguments="--spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.MariaDBDialect"
```

### 3. 启动用户端

用户端为静态页面，需通过 HTTP 打开：

```bash
cd frontend-logistics
python -m http.server 5500
# http://127.0.0.1:5500/index.html
```

也可在 VS Code 中右键 `frontend-logistics/index.html` → Open with Live Server。

### 4. 启动骑手端

```bash
cd frontend-courier
npm install
npm run dev        # http://localhost:5173
```

### 5. 演示账号

| 身份 | 手机号 | 密码 | 绑定站点 |
|---|---|---|---|
| 普通用户 | 19000000001 | `Demo5003!` | — |
| 跑腿骑手 | 19001000001 | `Demo5003!` | Demo North |
| 末端快递员 | 19002000002 | `Demo5003!` | Demo North |

用户端登录页只填写手机号；骑手端在登录页切换身份。
其余账号由 `db/generate_seed.py` 批量生成（`19001xxxxxxx` 为骑手，`19002xxxxxxx` 为快递员）。

## 测试

```bash
# 后端单元测试 + HTTP 冒烟（需要已启动的后端与已造数的库）
./mvnw test
python db/smoke_workflows.py --base-url http://127.0.0.1:8080

# 骑手端端到端测试（需要后端与数据库已启动）
cd frontend-courier
npx playwright test
```

## 文档索引

| 文档 | 内容 |
|---|---|
| `db/README.md` | 建库、造数、认证联调、演示账号 |
| `docs/api-contract.md` | 接口清单、鉴权矩阵、状态机 |
| `docs/backend-notes.md` | 后端实现说明 |
| `docs/database-design.md` | E-R、范式、索引策略 |
| `ORDER_WORKFLOW.md` | 订单流程说明 |

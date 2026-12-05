# SDSC5003 小组项目 · 智能物流与同城跑腿平台（Track 1）

一个以 MySQL 为核心的快递/跑腿全栈应用：用户下单后，物流单经过「上门取件 → 平台干线接力 → 末端送货到家」，
跑腿单则由骑手直接接单、取货，并用 4 位核销码完成送达。

> 本 README 目前由成员5 起草，用于让所有人能把项目跑起来；最终版本由报告/仓库负责人（成员6）整合。

## 目录结构

```
.
├── src/main/java/com/example/_003/   Spring Boot 后端（订单、跑腿、末端、鉴权）
├── sql/order-workflow.sql            成员2 的状态机迁移（已有库升级用）
├── db/
│   ├── schema.sql                    新建库用的完整建表脚本（含触发器）
│   ├── seed.sql                      站点/枢纽拓扑种子数据
│   └── README.md                     建库说明与与迁移脚本的关系
├── docs/
│   ├── api-contract.md               全部接口与鉴权矩阵（以代码为准）
│   ├── backend-issues.md             后端问题复核（已修/仍存）
│   └── screenshots/                  骑手端界面截图（报告用）
├── frontend-courier/                 骑手端（Vue3）：跑腿单 + 物流末端
├── ORDER_WORKFLOW.md                 成员2 的流程说明
└── pom.xml
```

> 用户端（下单/追踪）目前在 `member4-frontend` 分支，尚未合并到 main。

## 环境依赖

| 依赖 | 版本 | 说明 |
|---|---|---|
| JDK | **27** | `pom.xml` 的 `java.version=27` |
| Maven | 3.10.2 | 用仓库自带 `mvnw`，无需单独安装 |
| MySQL | 8.4（团队环境） | 本机也可用 XAMPP 的 MariaDB，见下方说明 |
| Node.js | ≥ 20 | 前端构建 |

## 启动步骤

### 1. 建库

```bash
mysql -u root -p -e "CREATE DATABASE IF NOT EXISTS test DEFAULT CHARSET utf8mb4"
mysql -u root -p test < db/schema.sql
mysql -u root -p test < db/seed.sql
```

### 2. 启动后端

```bash
./mvnw spring-boot:run
```

数据库账号密码在 `src/main/resources/application.properties`（默认 `root/123456`），
本机若不同，可用命令行覆盖：

```bash
./mvnw spring-boot:run -Dspring-boot.run.arguments="--spring.datasource.password="
```

**使用 MariaDB 时**还需要指定方言，否则 Hibernate 会生成 MariaDB 不支持的 `FOR UPDATE OF`：

```bash
./mvnw spring-boot:run -Dspring-boot.run.arguments="--spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.MariaDBDialect"
```

### 3. 启动骑手端

```bash
cd frontend-courier
npm install
npm run dev        # http://localhost:5173
```

### 4. 演示账号（密码均为 123456）

| 身份 | 手机号 | 绑定站点 |
|---|---|---|
| 跑腿骑手 | 13700137000 | 中环站 |
| 跑腿骑手 | 13700137001 | 九龙枢纽 |
| 跑腿骑手 | 13700137002 | 港岛枢纽 |
| 末端跑腿员 | 13900139002 | 中环站 |
| 末端跑腿员 | 13900139003 | 铜锣湾站 |
| 用户 | 13800138000 | — |

账号通过注册接口创建（不写死密码哈希），命令见 `frontend-courier/README.md`。

## 测试

```bash
cd frontend-courier
npx playwright test     # 需要后端与数据库已启动
```

## 文档索引

| 文档 | 内容 |
|---|---|
| `docs/api-contract.md` | 接口清单、鉴权矩阵、两套状态机 |
| `docs/backend-issues.md` | 后端问题复核与修复建议 |
| `db/README.md` | 建库脚本说明、与成员2 迁移脚本的关系 |
| `ORDER_WORKFLOW.md` | 成员2 的订单流程说明 |

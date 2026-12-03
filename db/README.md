# 本地数据库与认证联调

## 初始化

项目使用 Spring Boot、MySQL 8.4 和 Maven Wrapper。以下命令从仓库根目录运行，要求 MySQL 客户端和 Python 3 在 PATH 中。应用应使用单独的数据库账号。

```powershell
mysql -u root -p -e "CREATE DATABASE teamwork CHARACTER SET utf8mb4"
mysql --default-character-set=utf8mb4 -u root -p teamwork -e "SOURCE db/schema.sql"
python db/generate_seed.py --orders 500 --output "$env:TEMP/5003-seed.sql"
mysql --default-character-set=utf8mb4 -u root -p teamwork -e "SOURCE $($env:TEMP.Replace('\','/'))/5003-seed.sql"

$env:DB_URL = 'jdbc:mysql://localhost:3306/teamwork'
$env:DB_USER = '你的数据库账号'
$env:DB_PASSWORD = Read-Host '数据库密码' -MaskInput
$env:JWT_SECRET = [Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
.\mvnw.cmd '-Djava.version=21' spring-boot:run
```

示例适用于 PowerShell 7 和 JDK 21。使用仓库配置的 JDK 27 时，可以省略 `-Djava.version=21`。应用在签发与校验 JWT 时使用同一份服务端密钥。重启后如果更换密钥，客户端需要重新登录。

造数脚本默认生成 500 笔订单，物流和跑腿各一半。传入 `--orders 100000` 可生成 10 万笔订单，使用独立空库执行相同的建表和导入流程。固定 `--seed` 可复现抽样与状态分布。脚本使用预留 ID，面向新建测试库，已有库应按实际结构制定迁移脚本。日志中的合成历史与订单、派送批次一并导入。测试账号仅供开发环境使用。

| 角色 | 手机号 | 演示密码 |
| --- | --- | --- |
| 普通用户 | 19000000001 | Demo5003! |
| 骑手 | 19001000001 | Demo5003! |

## 认证接口

| 方法与路径 | 请求字段 |
| --- | --- |
| POST `/api/register/UserRegister` | `phone`、`password`，可选 `name` |
| POST `/api/register/RiderRegister` | `phone`、`password`、`position`，可选 `name` |
| POST `/api/login/UserLogin` | `phone`、`password` |
| POST `/api/login/RiderLogin` | `phone`、`password` |

骑手注册的 `position` 填现有仓库名称，例如 `Demo North`。前端可以直接调用 `GET /api/warehouse/getWarehouse` 生成选项。登录响应沿用 `UserID` 与 `token`，访问订单接口时发送 `Authorization: Bearer <token>`。普通用户可下单，骑手可请求当前派送并确认自己的行程。请求里的 `userId` 或 `riderId` 若存在，必须和登录账号一致。密码错误或无有效令牌返回 401，越权返回 403，同角色手机号重复返回 409。

仓库管理接口目前没有管理员账号可用，因此默认禁用。初始仓库可通过 SQL 导入。订单状态历史表供状态机模块记录创建和流转事件。跑腿扩展表以订单 ID 为主键，供跑腿模块保存取件备注与送达核销状态。

报告材料见 [数据库设计与范式分析](../docs/database-design.md)。

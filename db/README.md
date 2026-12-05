# 数据库初始化与认证联调

从仓库根目录执行。需要 MySQL 8.4、Python 3 和 JDK。以下示例使用 PowerShell 7 和 JDK 21，仓库配置的 JDK 27 可省略 `-Djava.version=21`。

```powershell
mysql -u root -p -e "CREATE DATABASE teamwork CHARACTER SET utf8mb4"
mysql --default-character-set=utf8mb4 -u root -p teamwork -e "SOURCE db/init.sql"

$seedFile = Join-Path $env:TEMP '5003-seed.sql'
python db/generate_seed.py --orders 500 --output $seedFile
mysql --default-character-set=utf8mb4 -u root -p teamwork -e "SOURCE $($seedFile.Replace('\','/'))"

$env:DB_URL = 'jdbc:mysql://localhost:3306/teamwork'
$env:DB_USER = '数据库账号'
$env:DB_PASSWORD = Read-Host '数据库密码' -MaskInput
$env:APP_JWT_SECRET = [Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
.\mvnw.cmd '-Djava.version=21' spring-boot:run
```

`db/init.sql` 依次运行基础建表和订单迁移，由迁移负责建立状态日志及触发器。从空库初始化时执行一次。对已有共享库，先核对当前表结构、历史状态以及旧的 `rider_id = -1` 记录，再编写迁移。

造数脚本使用固定随机种子，两类订单各占一半。已送达订单经过合法状态转换，日志由 MySQL 触发器写入。日志时间记录导入时的触发事件时间，订单和任务时间为模拟业务时间。压测时可在独立空库用 `--orders 100000` 生成 10 万笔订单。

| 角色 | 手机号 | 测试密码 |
| --- | --- | --- |
| 普通用户 | 19000000001 | Demo5003! |
| 干线骑手（Demo North） | 19001000001 | Demo5003! |
| 末端快递员（Demo North） | 19002000002 | Demo5003! |

## 认证接口

| 角色 | 注册 | 登录 |
| --- | --- | --- |
| 用户 | `POST /api/register/UserRegister` | `POST /api/login/UserLogin` |
| 骑手 | `POST /api/register/RiderRegister` | `POST /api/login/RiderLogin` |
| 快递员 | `POST /api/register/CourierRegister` | `POST /api/login/CourierLogin` |

登录请求使用 `phone`、`password`，响应字段为 `UserID` 和 `token`。注册可同时传 `name`，骑手与快递员还需传仓库名 `position`，站点列表可从 `GET /api/warehouse/getWarehouse` 获取。受保护接口用 `Authorization: Bearer <token>`。无凭证或密码错误返回 401，权限不足返回 403，同一角色手机号重复返回 409。仓库管理写入接口当前禁用，开发仓库可在初始化时导入。

## 验证

```powershell
.\mvnw.cmd '-Djava.version=21' test
python db/smoke_workflows.py --base-url http://127.0.0.1:8080
```

HTTP 验证需要在已导入模拟数据的独立测试库运行，因为它会新建账号和订单。流程覆盖三类账号、权限隔离、跨站物流、跑腿核销及重复接单。报告材料见[数据库设计与范式分析](../docs/database-design.md)。

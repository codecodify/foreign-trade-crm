# CRM Core

基于 Java 25、Spring Boot 4、Maven、MyBatis-Plus 和 MySQL 8.0 的外贸 CRM 后端核心聚合工程。

## 模块结构

根目录 `pom.xml` 作为父 POM 和 Maven 聚合入口，下辖 27 个平铺子模块（共 28 个 Maven 工程）：

| 模块 | 职责与内容 |
|---|---|
| `crm-core-common` | 纯 Java 分页工具、RFC 4180 CSV 解析与 UTF-8 BOM 生成、错误码接口、业务异常与通用注解 |
| `crm-core-system-api` / `crm-core-system` | 部门、用户、认证登录、RBAC 角色与菜单权限、行级部门数据权限、敏感字段脱敏输出、币种汇率、企业抬头与收款账户、离职工作交接，含 Flyway `V1`–`V8`、`V31`–`V33` |
| `crm-core-infra-api` / `crm-core-infra` | 本地安全文件存储、文件头格式校验与 SHA-256 摘要、业务单据附件与企业 Logo 上传下载及权限扩展点（`V35`） |
| `crm-core-customer-api` / `crm-core-customer` | 客户与联系人管理、建档防撞单与黑名单、公海流转规则与超期自动回收、批量 CSV 导入与主管合并（`V9`–`V13`） |
| `crm-core-activity-api` / `crm-core-activity` | 跟进记录、待办任务与工作台提醒中心（`V14`–`V15`） |
| `crm-core-product-api` / `crm-core-product` | 产品分类、多规格与多级价格阶梯、底价隔离与 CSV 批量导入（`V16`–`V17`） |
| `crm-core-lead-api` / `crm-core-lead` | 外贸线索管理、查重转化与 CSV 批量导入（`V18`–`V19`） |
| `crm-core-inquiry-api` / `crm-core-inquiry` | 询盘收件箱、自动分级、首响 SLA、待领池抢单与公共 HMAC Webhook 渠道（`V20`–`V21`、`V34`） |
| `crm-core-opportunity-api` / `crm-core-opportunity` | 商机阶段推进、赢输单与意向产品明细（`V22`–`V23`） |
| `crm-core-quotation-api` / `crm-core-quotation` | 外贸报价单与形式发票（PI）流转与利润试算（`V24`–`V25`） |
| `crm-core-order-api` / `crm-core-order` | 销售订单合同与履约节点追踪（`V26`–`V27`） |
| `crm-core-receipt-api` / `crm-core-receipt` | 分期回款计划与实收核销（`V28`–`V29`） |
| `crm-core-statistics` | 经营数据看板统计汇总（`V30`） |
| `crm-core-mail` | 企业邮箱配置（AES-256-GCM 加密）、IMAP 定时/手动收信匹配客户、单封人工收发回复与 HTML 白名单净化（`V36`） |
| `crm-core-composition` | 显式装配配置、MyBatis-Plus 插件（数据权限与分页）、公海定时回收与邮箱定时同步调度、可选演示数据初始化、安全过滤链、脱敏响应拦截与启动匿名审计 |
| `crm-core-server` | 启动类、运行配置、ArchUnit 架构与代码规范测试、打包检查与 MySQL 集成测试 |

只有 `crm-core-server` 打包生成可执行 Boot JAR，其余子模块均为普通 JAR。业务实现模块不能反向依赖 `crm-core-composition` 或 `crm-core-server`；`crm-core-common` 与各 `*-api` 模块不引入 Spring、MyBatis-Plus 或 Servlet 依赖。

## 本地开发

在 `core/` 目录执行以下操作。本机开发使用 MySQL 8.0 容器内的 `crm` 库（示例映射 `127.0.0.1:33062`）。

数据库连接与初始管理员密码通过环境变量或 `.gitignore` 忽略的 `crm-core-server/config/application-local.yaml` 注入（不会打入 JAR）：

- `CRM_DB_URL`
- `CRM_DB_USERNAME`
- `CRM_DB_PASSWORD`
- `CRM_ADMIN_INITIAL_PASSWORD`（首次建立 `admin` 账号用）
- `CRM_SECRET_KEY`（32 字节 Base64 对称加密主密钥，用于邮箱凭据 AES-256-GCM 加密，至少 16 位）
- `CRM_FILE_STORAGE_DIR`（默认 `./data/crm-files`，本地上传文件与附件存储目录）
- `CRM_MAIL_SYNC_ENABLED`（默认 `true`，是否启用邮箱后台定时收件同步）
- `CRM_DEMO_SEED_ENABLED`（默认 `false`；设为 `true` 时在空库首次启动注入示例外贸数据）

运行代码质量检查（禁用词扫描 + ArchUnit 架构检查 + 模块装配测试）：

```bash
./scripts/check-code-quality.sh
```

运行全模块编译、单元测试、架构检查与打包 runtime 验证（不连接外部 MySQL）：

```bash
./mvnw --batch-mode --no-transfer-progress verify
```

使用 Maven 启动本地服务（修改子模块代码后建议先 `install`）：

```bash
./mvnw --batch-mode --no-transfer-progress install
./mvnw -pl crm-core-server spring-boot:run -Dspring-boot.run.profiles=local
```

执行完整 MySQL 集成测试（`CoreApplicationIT`、`RolePermissionHttpIT`、`CustomerIT` 等）：

```bash
dept_it_db="crm_dept_it_$(uuidgen | tr -d '-' | tr '[:upper:]' '[:lower:]')"
user_it_db="crm_user_it_$(uuidgen | tr -d '-' | tr '[:upper:]' '[:lower:]')"
auth_it_db="crm_auth_it_$(uuidgen | tr -d '-' | tr '[:upper:]' '[:lower:]')"
./mvnw --batch-mode --no-transfer-progress -Pmysql-it verify \
  "-Dcrm.dept-it.database=$dept_it_db" \
  "-Dcrm.test.database=$dept_it_db" \
  "-Dspring.datasource.url=jdbc:mysql://127.0.0.1:33062/$dept_it_db?characterEncoding=UTF-8&connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true" \
  "-Dcrm.user-it.database=$user_it_db" \
  "-Dcrm.user-it.url=jdbc:mysql://127.0.0.1:33062/$user_it_db?characterEncoding=UTF-8&connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true" \
  "-Dcrm.auth-it.database=$auth_it_db" \
  "-Dcrm.auth-it.url=jdbc:mysql://127.0.0.1:33062/$auth_it_db?characterEncoding=UTF-8&connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true"
```

## 数据模型约定

- 数据库实体 `*PO`：普通 `class`，提供公开无参构造器及 `fromNew` / `toDomain` / `toView`。
- 请求、响应、跨模块 DTO：纯 Java `record`，长整型主键及金额在 HTTP JSON 中按规范序列化。
- 主键：`bigint`，应用侧雪花 ID（MyBatis-Plus `ASSIGN_ID`）。
- 逻辑删除：`deleted_millis bigint`，未删除为 `0`，删除后写入 UTC 毫秒时间戳；手写 SQL 显式过滤 `deleted_millis = 0`。
- 时间精度：事件时刻使用 `datetime(3)` 存 UTC（Java `Instant`），业务日期用 `date` / `LocalDate`，工作时间用 `time` / `LocalTime`。

更多目录规范、DDD 分层及编码细则见 `../docs/` 目录下的设计文档。

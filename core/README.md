# CRM Core

基于 Java 25、Spring Boot 4、Maven、MyBatis-Plus 和 MySQL 8.0 的外贸 CRM 后端核心工程。

## 模块结构

根目录 `pom.xml` 作为父 POM 和 Maven 聚合入口，下辖 5 个平铺子模块：

| 模块 | 职责与当前内容 |
|---|---|
| `crm-core-common` | 纯 Java 分页工具、错误码接口、业务异常与通用注解 |
| `crm-core-system-api` | 部门、用户、认证、角色权限等对外 Java 接口、当前登录上下文与 DTO，仅依赖 Common |
| `crm-core-system` | 部门、用户、认证登录、角色与权限（两阶段）、数据权限底座与敏感字段脱敏输出，含审计、作息配置及 Flyway V1–V8 迁移 |
| `crm-core-composition` | 显式装配模块配置、MyBatis-Plus 插件（数据权限与分页）、Flyway、安全过滤链、脱敏响应拦截、统一异常响应与端点权限检查 |
| `crm-core-server` | 启动类、运行配置、ArchUnit 架构检查、打包检查与 MySQL 集成测试 |

只有 `crm-core-server` 打包生成可执行 Boot JAR，其余 4 个模块均为普通 JAR。业务实现模块不能反向依赖 Composition 或 Server；Common 和 System API 不引入 Spring、MyBatis-Plus 或 Servlet 等框架依赖。

## 本地开发

在 `core/` 目录执行以下操作。本机开发使用 `mysql-8` 容器内的 `crm` 库（映射到本机 `127.0.0.1:33062`）。

真实数据库账号密码写在 `.gitignore` 忽略的 `crm-core-server/config/application-local.yaml` 中，不会被打入 JAR；新环境可先复制模板，再通过配置文件或 `CRM_DB_PASSWORD` 提供密码：

```bash
cp crm-core-server/config/application-local.yaml.example crm-core-server/config/application-local.yaml
```

运行默认编译、单测、架构与打包检查（不连接数据库，共 531 项测试）：

```bash
./mvnw --batch-mode --no-transfer-progress verify
```

使用 Maven 启动本地服务（修改子模块代码后需先执行 `install`）：

```bash
./mvnw --batch-mode --no-transfer-progress install
./mvnw -pl crm-core-server spring-boot:run -Dspring-boot.run.profiles=local
```

插件运行目录固定为 `crm-core-server/`，自动加载其 `config/` 下的外部配置。不要对整个 reactor 执行 `spring-boot:run`。也可以在打包后直接启动 JAR：

```bash
cd crm-core-server
java -jar target/crm-core-server-0.0.1-SNAPSHOT.jar --spring.profiles.active=local
```

执行完整 MySQL 集成测试（在默认 531 项基础上追加 97 项数据库集成测试，共 628 项）：

```bash
dept_it_db="crm_dept_it_$(uuidgen | tr -d '-' | tr '[:upper:]' '[:lower:]')"
user_it_db="crm_user_it_$(uuidgen | tr -d '-' | tr '[:upper:]' '[:lower:]')"
auth_it_db="crm_auth_it_$(uuidgen | tr -d '-' | tr '[:upper:]' '[:lower:]')"
role_it_db="crm_role_it_${auth_it_db#crm_auth_it_}"
./mvnw --batch-mode --no-transfer-progress -Pmysql-it verify \
  "-Dcrm.dept-it.database=$dept_it_db" \
  "-Dcrm.test.database=$dept_it_db" \
  "-Dspring.datasource.url=jdbc:mysql://127.0.0.1:33062/$dept_it_db?characterEncoding=UTF-8&connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true" \
  "-Dcrm.user-it.database=$user_it_db" \
  "-Dcrm.user-it.url=jdbc:mysql://127.0.0.1:33062/$user_it_db?characterEncoding=UTF-8&connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true" \
  "-Dcrm.auth-it.database=$auth_it_db" \
  "-Dcrm.auth-it.url=jdbc:mysql://127.0.0.1:33062/$auth_it_db?characterEncoding=UTF-8&connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true"
```

数据库集成测试要求每次使用全新库名（拒绝误连开发库 `crm` 或复用已有测试库），`RolePermissionHttpIT` 会按 `auth_it_db` 后缀派生 `crm_role_it_` 独立库。测试进程退出时会删除本次新建的临时库；`dept_it_db` 由系统模块新建、服务端 `CoreApplicationIT` 继续使用，因此由服务端测试进程删除。若只单独运行系统模块的测试，需要手动删除该库。其他部署环境可通过 `CRM_DB_URL`、`CRM_DB_USERNAME`、`CRM_DB_PASSWORD` 注入连接参数。

## 数据模型约定

- 数据库实体：普通 `class`，按需使用 Lombok `@Getter`、`@Setter`。
- 请求、响应、跨模块 DTO 和事件：优先使用 Java `record`。
- 主键：`bigint`，默认使用雪花 ID（MyBatis-Plus `ASSIGN_ID`）。
- 逻辑删除：`deleted_millis bigint`，正常为 `0`，删除后为 UTC 毫秒时间戳；手写 SQL 显式过滤 `deleted_millis = 0`。
- 时间精度：事件发生时刻使用 `datetime(3)` 存 UTC（Java `Instant`），业务日期用 `date`/`LocalDate`，工作时间用 `time`/`LocalTime`。
- 当前实现范围：已完成部门管理（03）、用户管理（02）、认证登录（01）、角色与权限两阶段（04）、数据权限底座（05）与敏感字段脱敏输出（06，文件导出待业务模块接入），迁移脚本 V1–V8。
- 分页规范：用户和角色列表分页共用 Common 的 `PageSize`，默认每页 10 条、上限 100 条。

更多目录规范、DDD 分层及业务细节见 `../docs/` 目录下的相关文档。

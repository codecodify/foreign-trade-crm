# CRM Core

Java 25、Spring Boot 4、Maven、MyBatis-Plus 和 MySQL 8.0 的 CRM 项目。

## 模块结构

根 `pom.xml` 是父 POM 与聚合器，子模块平铺：

| 模块 | 当前内容 |
|---|---|
| `crm-core-common` | 纯 Java 错误码与业务异常基础类型 |
| `crm-core-system-api` | DeptApi/DeptDto、UserApi/OnlineStatusApi 及纯 Java DTO，依赖 Common |
| `crm-core-system` | 部门、用户、认证和最小 RBAC 实现，含审计、作息及 V1–V6 迁移 |
| `crm-core-composition` | 显式装配 System、分页、Flyway 与统一错误映射 |
| `crm-core-server` | 启动、运行配置、模块边界/装配测试与 MySQL 接入 IT |

只有 Server 生成可执行 Boot JAR，其余四个是普通 JAR。业务模块不能反向引用 Composition/Server；Common、System API 不携带框架依赖。

## 本地开发

从本目录运行。数据库使用已有 `mysql-8` 容器中的 `crm` 库，宿主机地址为 `127.0.0.1:33062`。

实际凭据保存在 Git 忽略的 `crm-core-server/config/application-local.yaml` 中，并且不会随 JAR 打包。其他开发环境可以从模板创建配置，再通过 `CRM_DB_PASSWORD` 提供密码：

```bash
cp crm-core-server/config/application-local.yaml.example crm-core-server/config/application-local.yaml
```

编译、打包（不连接本地数据库）：

```bash
./mvnw --batch-mode --no-transfer-progress verify
```

使用 Maven 启动，先将父 POM 与模块安装到本地 Maven 仓，再只运行 Server：

```bash
./mvnw --batch-mode --no-transfer-progress install
./mvnw -pl crm-core-server spring-boot:run -Dspring-boot.run.profiles=local
```

插件的工作目录固定为 Server，自动读取其外部 `config/`。不要对整个 reactor 执行 `spring-boot:run`；修改其他模块后先重新执行根目录的 install。

也可以在 verify 后，从 `crm-core-server/` 运行打包产物：

```bash
java -jar target/crm-core-server-0.0.1-SNAPSHOT.jar --spring.profiles.active=local
```

执行真实 MySQL 接入验证：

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

System 只新建本次专用测试库，拒绝已有库、开发库名及实际 URL/catalog 不一致；在 Flyway 前校验实际数据源与迁移目标，清理时再次检查 catalog 和 server_uuid。DeptIT 与 Server 使用同一个 crm_dept_it_ 库；UserIT 和 AuthIT 分别使用独立的 crm_user_it_ 和 crm_auth_it_ 库。Server 使用连接内临时表执行接入探针。测试结束后核对所有权、活动连接并删除本次部门、用户和认证测试库；测试框架不自动删库，以便下游 Server 使用部门库。其他部署环境通过 `CRM_DB_URL`、`CRM_DB_USERNAME`、`CRM_DB_PASSWORD` 提供数据库配置。

默认 verify 执行 System 283 项单测、Server 108 项单测和 10 项制品与依赖策略 IT，共 401 项。mysql-it 增加 DeptIT 22 项、UserIT 25 项、AuthIT 21 项与 Server 接入 IT 1 项，共 470 项。

部门保留原有 RR 旧快照、删除审计和固定 103/1030 段边界回归，并新增测试库防误连/防误清理、字符串 ID、统一错误体及内部包依赖检查。真实 IT 必须显式设置以上七个参数，不再默认使用 crm_dept_it/crm；每次运行使用新库名，凭据与实际本地配置保持原样。

System 的 dept 包采用 adapter/application/domain/infrastructure。DeptApplicationService 组织事务和端口调用；应用输入输出归 application.dto，领域 Dept/DeptName/DeptStatus 维护组织规则，DeptTreeBuilder 基于 DeptView 组树并保持包内可见。DeptPersistenceAdapter 实现领域仓储和应用查询端口，DeptPO、Mapper 和 Wrapper 仅在基础设施使用；审计来源仍归 system.support.audit。

部门 adapter.web 根包只保留 Controller，HTTP 输入/输出分别归 request、response，三态与编解码归 binding。仅公开跨包所需转换及 ID 文本入口，内部解析继续包内可见，并有持续回归；目录和子包依赖由可复用架构规则约束，支持按真实用例继续分组。

负责人校验器通过 Optional 构造注入在启动时选择：零实现允许，单实现或唯一 @Primary 正常使用，候选歧义阻止启动；删除保护继续按多实现顺序执行。公开 DeptDto 有完整字段映射回归，树 DTO 的直接构造及文档示例均保证 children 为不可变快照。

[部门 DDD 分层设计](../docs/功能模块/core/system模块/03-部门管理/DDD分层设计.md)已落实到代码、测试和架构约束。公开 System API、运行配置及五个 Maven 模块保留；客户归属、公海和交接继续归各业务域，详见[业务分层调研](../docs/JavaCRM业务分层与模块划分调研.md)。

HTTP 响应中的 id/parentId/leaderUserId 为字符串，可空负责人仍为 null；JSON 请求兼容规范十进制字符串与非负整数，GET/DELETE 的 id 使用相同文本规则，拒绝隐式截断和溢出。DeptApi/DeptDto 与数据库仍使用 long/Long。validateDeptsExist 只要求存在且未删除，禁用部门仍可查询和参与组织范围；用户创建/换部门已由 UserDeptPort 在事务内锁定校验部门存在且启用，旧快照下禁用/删除与新挂靠由真实 MySQL 回归覆盖。

部门创建/更新的 sort、status 共用严格的 32 位 JSON 整数规则，拒绝小数、指数、字符串、布尔、容器及溢出；创建缺失/null 仍使用默认值。更新可空性由纯 Java DeptUpdateCommand 统一检查，每个 FieldChange 对象必须存在，只有负责人允许显式清空；直接 Java 调用也在访问仓储前拒绝非法命令。架构回归禁止 adapter.web/adapter.api 直接依赖领域仓储、基础设施、BaseMapper 或 @Mapper 接口，应用 DTO 到响应的映射保留，ORM 对象不越过持久化端口。

Common/API 在 validate 阶段执行 Enforcer 白名单检查，包括父 POM 继承和传递依赖：Common 无非 test 依赖，API 的非 test 依赖仅允许 Common；test 库不受此限制。Maven 策略 IT 在临时目录复制真实 POM 并离线调用当前 Maven，不修改工作区或本地制品。

打包检查只将一个探针类附加到正式 JAR 的类路径，不加入测试库或其他夹具；检查数据源、SqlSessionFactory、事务管理器和分页配置，但不启动连接池。MyBatis-Plus Starter 仅经 Composition 作为生产依赖传入，Server 不用 test 声明覆盖它。System 扫描保留 TypeExcludeFilter，测试配置须显式导入。

Failsafe 的默认安全回归与 mysql-it 使用独立执行和 summary 文件。Lombok 用于 System 部门实体和 Server 测试夹具，处理器在各自模块显式配置。

应用、领域与基础设施目录维持当前规模：application 的服务/包内助手、dto、port，domain 的 model/repository，以及同包的 persistence 三类。新增内部角色约束：领域模型不引用仓储，仓储与应用端口为接口，DTO/端口不携带公开 System API 或领域模型；持久化只引用显式登记的应用查询端口，不接入负责人校验、删除守卫或应用审计来源。DeptTreeBuilder 保持只依赖 Java/应用 DTO 的包内助手。

公开部门接口继续平铺在 system.api.dept，DeptApiImpl 留在 adapter.api，私有 toDto 映射不额外拆类。公开接口 Javadoc 明确空集合、缺失/删除、禁用事实、负责人及顺序语义；ID 保持 long/Long。API 适配器只引用本能力公开契约和应用入口/DTO，不引用 Web、内部端口或存储。后代 ID 在适配器以 Set.copyOf 保证不可变快照；现有接口签名和业务语义保持。

SystemModuleConfiguration 将组件扫描限定在 System，并使用 TypeExcludeFilter 隔离测试配置。MapperScan 只扫描部门、用户、认证和角色的持久化包，以 @Mapper 过滤接口。装配测试验证仓储和查询端口的唯一提供者，以及 Mapper 注册范围。

测试启动类 DeptItApplication 已迁至 System 的 src/test/java/com/codecodify/crm/testing/system，独立宿主未选用时不会被 System 组件扫描带入，显式 classes 选用仍可装配。组件边界以普通相邻模块/未导入 Composition 配置作负例，显式 Import 可加载；单测与正式包共享组件/Mapper 扫描声明及 Import 链校验。Boot 内嵌四个普通库逐条比较全部文件内容，忽略 ZIP 顺序/时间戳，拦截类及资源不一致。生产配置和部门业务保持。

目录增长按[统一分包规范](../docs/Java业务模块目录与分包规范.md)实施。架构测试集中于 Server 的 architecture/，全局模块与部门分别维护规则，测试夹具不会进入生产类快照或正式 JAR。

## 数据模型约定

- 数据库实体：普通 `class`，按需使用 Lombok `@Getter`、`@Setter`。
- 请求、响应、跨模块 DTO 和事件：优先使用 Java `record`。
- 主键：`bigint`，默认由应用生成雪花 ID。
- 逻辑删除：`deleted_millis bigint`，正常为 `0`，删除后为 UTC 毫秒时间戳；自定义 SQL 显式过滤已删除记录。
- 当前已实现部门、用户、认证登录、最小 RBAC 与 V1–V6 迁移。认证子域提供真实会话，Composition 装配请求和方法授权，审计取真实登录身份。完整角色管理、角色范围引用、数据权限与脱敏按后续阶段接入。

用户 HTTP 工作时间仅接受 HH:mm / HH:mm:ss，领域拒绝小数秒，精度与 TIME(0) 一致。UserProfileValidator 在创建/更新应用入口共享 Jakarta 邮箱与长度约束，HTTP 和直接 Java 调用均受保护；FieldChange 缺失不改、显式 null 清空仍保留。WorkTimeProperties 绑定后校验整秒、非空和 start < end；分页 deptId 只有缺失表示不过滤，空串/空白/溢出由 UserHttpIds 统一拒绝。V3 增加负责人引用索引，V4 留存并修复旧异常作息，历史 V1–V3 不变。部门写入/用户删除由 SystemWriteTransactions 编排完整 REQUIRED 事务：独立死锁最多三次，外层事务不重放且整体回滚，冲突耗尽返回 1002000001。新密码统一非空白、至少 6 字符/最多 72 UTF-8 字节，历史短旧密码可升级。最新结果见[用户边界复审记录](../docs/功能模块/core/system模块/02-用户管理/代码设计.md#10-边界复审修复2026-11-01)。

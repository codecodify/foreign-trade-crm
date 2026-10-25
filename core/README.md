# CRM Core

Java 25、Spring Boot 4、Maven、MyBatis-Plus 和 MySQL 8.0 的 CRM 项目。

## 模块结构

根 `pom.xml` 是父 POM 与聚合器，子模块平铺：

| 模块 | 当前内容 |
|---|---|
| `crm-core-common` | 纯 Java 基础模块，仅包说明 |
| `crm-core-system-api` | 公开契约模块，仅包说明，依赖 Common |
| `crm-core-system` | 本模块的组件扫描配置入口，业务子域待实现 |
| `crm-core-composition` | 显式装配 System 与现有 MyBatis-Plus 分页配置 |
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
./mvnw --batch-mode --no-transfer-progress -Pmysql-it verify
```

集成验证只创建当前连接内的临时表，不创建永久业务表。其他部署环境通过 `CRM_DB_URL`、`CRM_DB_USERNAME`、`CRM_DB_PASSWORD` 提供数据库配置。

默认 verify 执行模块方向、纯 Java 边界和显式装配测试，不连接数据库；`mysql-it` 才执行真实接入 IT。Lombok 当前仅用于 Server 的测试夹具，业务实体出现后在所属实现模块配置处理器。

## 数据模型约定

- 数据库实体：普通 `class`，按需使用 Lombok `@Getter`、`@Setter`。
- 请求、响应、跨模块 DTO 和事件：优先使用 Java `record`。
- 主键：`bigint`，默认由应用生成雪花 ID。
- 逻辑删除：`deleted_millis bigint`，正常为 `0`，删除后为 UTC 毫秒时间戳；自定义 SQL 显式过滤已删除记录。
- 当前仅有工程骨架、基础数据访问与分页。没有业务实体、Controller、业务表或迁移；认证授权、数据权限、审计身份和脱敏随对应模块实现。

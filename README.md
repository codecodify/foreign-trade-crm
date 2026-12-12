<div align="center">

# Foreign Trade CRM（简贸CRM）

**面向外贸团队与中小出口企业的自托管开源 CRM 系统**

*Self-hosted open-source Foreign Trade / Export CRM built with Java 25, Spring Boot 4, React 19, MySQL 8 & Docker.*

<p>
  <a href="https://crm.codecodify.com/"><img src="https://img.shields.io/badge/Website-crm.codecodify.com-0F766E.svg" alt="Official Website"></a>
  <a href="https://crm-demo.codecodify.com"><img src="https://img.shields.io/badge/Online%20Demo-Live-brightgreen.svg" alt="Online Demo"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-AGPL--3.0-blue.svg" alt="AGPL-3.0 License"></a>
  <img src="https://img.shields.io/badge/Java-25-orange.svg" alt="Java 25">
  <img src="https://img.shields.io/badge/Spring%20Boot-4.1-6DB33F.svg" alt="Spring Boot 4.1">
  <img src="https://img.shields.io/badge/React-19-61DAFB.svg" alt="React 19">
  <img src="https://img.shields.io/badge/MySQL-8.0-4479A1.svg" alt="MySQL 8.0">
  <img src="https://img.shields.io/badge/Docker-Compose-2496ED.svg" alt="Docker Compose">
</p>

<p>
  <a href="https://crm.codecodify.com/">产品官网</a> ·
  <a href="#官网与在线演示">在线演示</a> ·
  <a href="#为什么选择-foreign-trade-crm">为什么选择我们</a> ·
  <a href="#业务主线一览">业务主线</a> ·
  <a href="#核心功能">核心功能</a> ·
  <a href="#5-分钟快速部署">5 分钟部署</a> ·
  <a href="#技术栈与工程设计">技术架构</a> ·
  <a href="#开源版与商业服务">商业授权与定制</a> ·
  <a href="#本地开发与测试">本地开发</a>
</p>

</div>

---

## 官网与在线演示

- **产品官网**：[https://crm.codecodify.com/](https://crm.codecodify.com/)（产品介绍、私有化代部署与商业授权方案）
- **演示地址**：[https://crm-demo.codecodify.com](https://crm-demo.codecodify.com)
- **体验账号**：`admin` / `admin123`
- **数据说明**：已内置外贸示例数据（企业抬头、多币种银行账户、产品、客户、线索、询盘与待办），演示环境**每天凌晨 04:00 自动重置**，请勿修改体验账号密码或录入真实敏感资料。

---

## 为什么选择 Foreign Trade CRM

很多外贸团队在挑选 CRM 时，往往会遇到几个很现实的问题：

- **按人头收年费越用越贵**：传统外贸 SaaS 往往按账号数和年限收费，团队扩张后软件开支很快上涨，续费压力大。
- **客户与邮件数据不在自己手里**：客户联系方式、报价单价格体系、历史往来邮件全存在第三方云端，心里始终不踏实。
- **业务员离职容易带走资源**：客户跟进记录、未回复询盘、待办任务和往来邮件分散在个人电脑或微信里，交接一团乱。
- **通用 CRM 不贴合外贸场景**：缺少全公司防撞单查重（域名、邮箱、电话、WhatsApp）、免费邮箱排除、多币种报价与形式发票（PI）打印、公海超期自动回收等外贸刚需能力。

**Foreign Trade CRM** 希望提供一套**真正可私有化自托管、代码规范、开箱即用**的外贸开源 CRM：社区版不限制账号数量，支持 Docker 一键部署到自己的服务器或内网机器上，拿来就能跑通日常外贸跟单业务；如果你的团队有更高的安全合规、深度集成或专属定制需求，也可以基于这套清晰的模块化架构平滑扩展。

---

## 业务主线一览

```mermaid
flowchart LR
    A["独立站表单 / 询盘收件箱"] --> B["查重与黑名单拦截"]
    B --> C["线索转化 / 私海客户"]
    C <-->|"超期自动回收 / 领取"| D["客户公海池"]
    C --> E["跟进记录 / 待办提醒 / 企业邮箱"]
    E --> F["商机漏斗 & 产品阶梯价"]
    F --> G["多币种报价单 / PI 打印"]
    G --> H["销售订单 & 回款核销"]
    H --> I["经营数据看板"]
```

---

## 核心功能

社区开源版已覆盖中小外贸团队从获客到回款的日常核心业务，**无账号数限制、无隐藏功能锁**：

| 业务模块 | 已包含能力 | 解决的实际问题 |
|---|---|---|
| **组织权限与数据隔离** | 部门树、员工班次设置、首次登录强制改密、基于 RBAC 的菜单/按钮/接口权限、行级部门数据范围、手机号/邮箱/WhatsApp 按权限脱敏 | 控制不同业务组互相不可见客户，防止随意导出或截屏带走联系方式 |
| **防撞单客户与公海流转** | 私海/公海客户与多联系人档案、全公司查重（公司名/域名/邮箱/电话/WhatsApp，支持排除 Gmail 等免费邮箱）、黑名单拦截、私海名额上限、定时与手动公海回收、客户转移/合并与协作成员 | 避免多人撞单抢客户，倒逼业务员及时跟进，沉睡客户自动回流再分配 |
| **询盘接入与线索管理** | 独立站 Webhook 接入（`POST /public-api/inquiry/webhook`，HMAC-SHA256 签名 + ±5 分钟时间校验 + 单 IP 限流）、询盘收件箱与首响 SLA 提醒、分级分配、线索转客户 | 直接对接 Shopify、WordPress 或独立站表单，新询盘及时分配不漏单 |
| **基础企业邮箱（IMAP/SMTP）** | 员工绑定工作邮箱（凭证经 `CRM_SECRET_KEY` 以 AES-256-GCM 加密保存）、定时/手动收信并自动匹配客户档案、在客户 360 与询盘页单封人工回复、服务端过滤危险 HTML 并隔离预览正文 | 把客户往来邮件留在系统内与客户档案关联，避免换电脑或离职丢失沟通记录 |
| **产品库与多币种报价 / PI** | 产品分类与数量阶梯定价、企业中英文抬头/Logo/税号/默认条款配置、多币种收款银行账号（USD / EUR / CNY 等）、多币种报价单与形式发票（PI）打印自动带出企业抬头与对应币种收款信息 | 统一公司报价底价与 PI 模板，业务员不用再手动改 Excel/Word 对抬头和银行账号 |
| **订单、回款与经营看板** | 商机销售漏斗、销售订单与履约状态追踪、回款计划与实收核销、跟进记录与待办提醒中心、经营统计看板（含公海周转与跟进计划卡片） | 老板和主管随时掌握本月询盘、报价、成交订单、应收与实收回款进度 |
| **批量导入、附件与离职交接** | 客户/线索/产品两步式 CSV 导入（UTF-8 BOM 模板，自动识别 UTF-8 / GB18030，行级预览校验）、本地安全附件存储（按单据权限校验下载）、离职员工一键统计并移交客户/线索/询盘/待办且同步停用账号 | 老数据快速迁移上系统，员工离职几分钟内平稳交接不断档 |

---

## 5 分钟快速部署

### 环境要求

- Docker >= 24.0
- Docker Compose v2

### 启动步骤

1. 克隆仓库并复制环境变量模板：

   ```bash
   git clone https://github.com/codecodify/foreign-trade-crm.git
   cd foreign-trade-crm
   cp .env.example .env
   ```

2. 打开 `.env` 文件，务必修改其中的密码与密钥：
   - `CRM_DB_PASSWORD`、`CRM_MYSQL_ROOT_PASSWORD`：MySQL 数据库密码
   - `CRM_ADMIN_INITIAL_PASSWORD`：系统首次启动自动创建的管理员 `admin` 初始密码
   - `CRM_SECRET_KEY`：执行 `openssl rand -base64 32` 生成 32 字节 Base64 主密钥（用于加密存储邮箱凭据）
   - **想快速体验完整界面？** 将 `CRM_DEMO_SEED_ENABLED=true`，系统在空库首次启动时会自动生成一套外贸演示数据（企业抬头、多币种银行户、示例产品、客户、线索、询盘与待办）。

3. 构建并后台启动 MySQL、Java 后端与 Nginx 前端：

   ```bash
   docker compose up -d --build
   ```

4. 查看后端日志，等待 Flyway 完成数据库迁移（V1–V36）且健康检查通过：

   ```bash
   docker compose logs -f backend
   ```

5. 浏览器访问 `http://localhost:8088`（或 `.env` 中自定义的 `CRM_WEB_PORT`）：
   - 默认管理员账号：`admin`
   - 初始密码：你在 `.env` 中设置的 `CRM_ADMIN_INITIAL_PASSWORD`（首次登录后系统会强制要求修改密码）

### 环境变量说明

完整模板见 [.env.example](.env.example)，容器配置见 [docker-compose.yml](docker-compose.yml)：

| 变量名 | 默认值 | 说明 |
|---|---|---|
| `CRM_WEB_PORT` | `8088` | 对外 HTTP 访问端口 |
| `CRM_DB_NAME` | `crm` | MySQL 数据库名称 |
| `CRM_DB_USERNAME` | `crm` | MySQL 用户名 |
| `CRM_DB_PASSWORD` | 无（必填） | MySQL 用户密码 |
| `CRM_MYSQL_ROOT_PASSWORD` | 无（必填） | MySQL root 密码 |
| `CRM_ADMIN_INITIAL_PASSWORD` | 无（首次创建必填） | 自动初始化管理员 `admin` 的初始密码 |
| `CRM_SECRET_KEY` | 空 | 32 字节 Base64 对称加密主密钥（至少 16 位；保存/使用邮箱凭据时必填） |
| `CRM_FILE_STORAGE_DIR` | `/data/crm-files` | 容器内本地上传文件与单据附件存储目录 |
| `CRM_MAIL_SYNC_ENABLED` | `true` | 是否开启企业邮箱后台定时收件同步 |
| `CRM_DEMO_SEED_ENABLED` | `false` | 仅当系统尚无客户与产品记录时注入一套示例外贸数据 |

---

## 技术栈与工程设计

相比很多难以二次开发的开源后台项目，本项目在立项之初就按照**可长期演进、便于企业私有化定制**的标准设计工程结构：

- **后端（`core/`）**：Java 25 + Spring Boot 4.1 + Spring Security + MyBatis-Plus 3.5 + Flyway（V1–V36）+ MySQL 8.0
  - 采用**模块化单体架构**，划分为 27 个 Maven 子模块（`common`、`*-api` 对外接口层、各业务域实现模块、`composition` 显式装配层与 `server` 启动层），模块间单向依赖，不直接跨模块读写他人数据表。
  - 内置 **ArchUnit 架构边界测试 + OOD 代码规范测试 + 真实 MySQL 集成测试**，二次开发不易改坏模块边界。
  - 安全实践到位：全部接口默认鉴权（匿名接口须显式标注并经启动审计）、行级数据权限拦截器、敏感联系方式按权限脱敏、上传文件头校验与防越权下载、邮箱凭据 AES-256-GCM 加密。
- **前端（`web/`）**：React 19 + TypeScript 5.8 + Vite 6 + Tailwind CSS v4 + Radix UI + TanStack Query / Table + Zustand + Vitest
  - 支持浅色与深色模式，提供完整的业务列表、详情抽屉、客户 360 视图、报价/PI 打印视图与安全邮件正文预览。

### 仓库结构

```text
foreign-trade-crm/
├── core/                         # Java 25 / Spring Boot 4 后端聚合工程（27 个 Maven 子模块）
│   ├── crm-core-common/          # 公共基础工具（雪花 ID、CSV 解析等，纯 Java 无框架依赖）
│   ├── crm-core-system*/         # 组织、用户、角色权限、数据权限、脱敏、币种、企业抬头、离职交接
│   ├── crm-core-infra*/          # 本地文件与单据附件存储
│   ├── crm-core-customer*/       # 客户档案、联系人、查重与黑名单、公海私海流转、转移合并
│   ├── crm-core-inquiry*/        # 询盘收件箱、分级分配、独立站 Webhook
│   ├── crm-core-lead*/           # 线索管理与转化
│   ├── crm-core-activity*/       # 跟进记录、待办任务与提醒
│   ├── crm-core-product*/        # 产品分类、产品档案与阶梯价
│   ├── crm-core-opportunity*/    # 商机与销售漏斗
│   ├── crm-core-quotation*/      # 多币种报价单与 PI
│   ├── crm-core-order*/          # 销售订单与合同
│   ├── crm-core-receipt*/        # 回款计划与实收核销
│   ├── crm-core-statistics/      # 经营数据看板
│   ├── crm-core-mail/            # 企业邮箱 IMAP/SMTP 收发与客户匹配
│   ├── crm-core-composition/     # 显式模块装配、统一安全链与定时任务
│   └── crm-core-server/          # 可执行启动入口、ArchUnit 规则与集成测试
├── web/                          # React 19 + TypeScript + Vite 前端应用
├── docker-compose.yml            # 一键容器化部署配置
├── .env.example                  # 部署环境变量模板
└── LICENSE                       # AGPL-3.0 开源协议
```

---

## 开源版与商业服务

本项目采用 **Open-Core（开源核心）** 模式运作：社区开源版代码公开、免费自托管、不限制使用人数，适合中小外贸团队自助部署，也方便技术团队自行评估与二次开发。

如果您的企业需要免除 AGPL-3.0 开源义务的闭源商业授权、专属运维支持，或希望按公司业务流程快速定制高级能力，可考虑商业支持与定制服务：

| 对比项 | 社区开源版（免费） | 商业授权 / 企业定制服务 |
|---|---|---|
| 外贸核心主流程（客户/查重/公海/询盘/报价 PI/订单/回款/邮箱/看板） | ✅ 完整包含，不限人数 | ✅ 包含并持续兼容升级 |
| 私有化自托管（Docker Compose） | ✅ 支持 | ✅ 协助部署、升级与性能调优 |
| 开源协议 | AGPL-3.0（修改并提供网络服务须开源对应代码） | **商业授权**（可闭源二开、OEM 发行、自定义品牌去标） |
| 进阶企业能力（可按需选配或定制） | 社区按需自行开发 | 多租户隔离、自定义审批流与业绩提成、ERP/财务/海关数据/WhatsApp 集成、AI 询盘分析与外贸邮件辅助 |
| 技术支持与交付 | GitHub Issues 社区交流 | 专属技术支持、二次开发与私有化交付 |

### 交流与商务联系

- **使用问题、Bug 反馈或功能建议**：欢迎直接在 [GitHub Issues](https://github.com/codecodify/foreign-trade-crm/issues) 或 [Discussions](https://github.com/codecodify/foreign-trade-crm/discussions) 提交。
- **商业授权、私有化部署协助或企业定制咨询**：
  - 服务与价格说明：[https://crm.codecodify.com/#pricing](https://crm.codecodify.com/#pricing)
  - 邮箱：[79627084@qq.com](mailto:79627084@qq.com)
  - 微信：`rust-golang`（添加时可备注“外贸 CRM”）

<p>
  <img src="https://image.codecodify.com/uploads/image/2026/go-rust.jpg" width="180" alt="微信二维码（微信号：rust-golang）" />
</p>

---

## 本地开发与测试

- **后端（`core/`）**：环境准备、数据库初始化与集成测试说明见 [core/README.md](core/README.md)。常用命令：

  ```bash
  cd core
  ./scripts/check-code-quality.sh
  ./mvnw --batch-mode --no-transfer-progress verify
  ```

- **前端（`web/`）**：需要 Node.js >= 22 与 pnpm：

  ```bash
  cd web
  pnpm install
  pnpm dev          # 开发模式默认将 /admin-api 代理到 http://127.0.0.1:8080
  pnpm run test     # 运行前端单元测试
  pnpm run build    # 类型检查并构建生产产物
  ```

---

## 开源协议

本项目基于 **GNU Affero General Public License v3.0（AGPL-3.0）** 协议开源，完整条款见 [LICENSE](LICENSE)。

如需在闭源商业产品、SaaS OEM 或企业内部闭源定制场景中免除 AGPL-3.0 义务，请联系项目作者获取商业授权。

如果这个项目对你的外贸团队或研发选型有帮助，欢迎点一个 **Star** 支持持续更新。

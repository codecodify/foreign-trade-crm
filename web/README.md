# 外贸 AI CRM 前端工作台 (`web/`)

基于 **React 19 + TypeScript + Vite + Tailwind CSS v4 + shadcn/ui + TanStack Query v5 + TanStack Table v8** 构建的外贸 CRM 前端单页应用，采用 **暖砂极简（Warm Stone & Pine）** 设计系统并支持浅色 / 深色（Dark Mode）/ 跟随系统三态切换。

当前版本已完整覆盖 **M0 前端基础设施 + M1 全量核心业务闭环**（认证与强制改密、今日工作台、System 系统管理 6 项、Customer 客户管理 5 项 + 360° 详情抽屉 + 全局 `⌘K` 防撞单查重、Activity 跟进/待办/提醒 3 项）。

---

## 目录结构

```text
web/
├── index.html                  # 无闪烁主题初始化脚本
├── vite.config.ts              # Vite 配置与 /admin-api 代理
├── vitest.config.ts            # Vitest + jsdom 测试配置
├── src/
│   ├── styles/globals.css      # Warm Stone & Pine 语义变量与 Tailwind v4 主题
│   ├── core/
│   │   ├── api/                # HTTP 客户端、401/403 守卫、FieldChange 局部更新载荷构建
│   │   ├── auth/               # Zustand 会话状态、权限判断与路由守卫
│   │   ├── extensions/         # Core / Pro / Custom 单向扩展注册表
│   │   ├── layout/             # AppShell、导航菜单、全局防撞单查重与改密弹窗
│   │   ├── theme/              # Light / Dark / System 主题状态管理
│   │   └── utils/              # dayjs UTC/本地时间、多币种与国家格式化、树工具
│   ├── components/
│   │   ├── ui/                 # 基于 Radix UI 的 shadcn/ui 原语
│   │   └── common/             # DataTable、FilterBar、DetailDrawer、TreeSelect、UserSelect、MaskedValue 等
│   └── modules/
│       ├── auth/               # 登录页、首次登录强制改密页
│       ├── workspace/          # M1 今日工作台
│       ├── system/             # 部门、用户、角色与数据权限、菜单、登录日志、币种与汇率
│       ├── customer/           # 客户档案（含 360° 抽屉、转移合并、CSV 导出）、联系人、公海、公海规则、黑名单
│       └── activity/           # 跟进记录、待办任务、提醒中心
```

---

## 本地开发与联调

1. 确保后端 `core/` 已通过本地配置启动在 `http://127.0.0.1:8080`（参见 `../core/README.md`）。
2. 复制环境变量模板并安装依赖：

```bash
cd web
cp .env.example .env.local
pnpm install
pnpm dev
```

默认访问 `http://localhost:5173`，所有 `/admin-api/**` 请求由 Vite 自动代理至 `VITE_API_TARGET`（默认 `http://127.0.0.1:8080`）。

---

## 质量校验与静态构建

```bash
pnpm run typecheck   # TypeScript 严格类型检查
pnpm run lint        # ESLint 静态检查
pnpm run test        # Vitest 单元测试与组件守卫测试
pnpm run build       # 构建生产静态产物至 web/dist/
```

---

## 私有化静态部署（Nginx 示例）

构建产物 `web/dist/` 为纯静态资源（无需 Node.js SSR 进程），可直接挂载至 Nginx 并反代后端 `/admin-api`：

```nginx
server {
    listen 80;
    server_name crm.example.com;

    root /var/www/ai-crm-web/dist;
    index index.html;

    location /admin-api/ {
        proxy_pass http://127.0.0.1:8080;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
    }

    location / {
        try_files $uri $uri/ /index.html;
    }
}
```

---

## 开源协议合规说明

本项目（`core` + `web`）采用 **AGPL-3.0 + 商业双授权** 模式。`web/package.json` 全部直接与开发依赖均经核验为 **MIT / Apache-2.0 / ISC / BSD** 等宽松开源协议，未引入 GPL 或商业受限前端组件库。

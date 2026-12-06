#!/usr/bin/env zsh
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
CORE_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"

echo "==> [1/2] 检查新增与修改代码中的禁用黑话词汇..."
FORBIDDEN_PATTERN='契约|编排|投影|三态|存在性|当前读|可信操作者|可信审计|夹具|替身|探针|哨兵|宿主|闩锁|候选歧义|首选候选|宽范围|静默降级|静默跳过|同侧端口|载体|收口|不宣称|编码代理|开发提示词|一等公民|内聚承担|硬校验|终态封存|状态跃迁|受控|底座|基座|赋能|抓手|范式|孤儿数据|零权限沙箱|锚定'

if rg -n --glob '!**/db/migration/**' "$FORBIDDEN_PATTERN" \
    "$CORE_DIR/crm-core-common/src" \
    "$CORE_DIR/crm-core-system-api/src" \
    "$CORE_DIR/crm-core-system/src" \
    "$CORE_DIR/crm-core-infra-api/src" \
    "$CORE_DIR/crm-core-infra/src" \
    "$CORE_DIR/crm-core-customer-api/src" \
    "$CORE_DIR/crm-core-customer/src" \
    "$CORE_DIR/crm-core-product-api/src" \
    "$CORE_DIR/crm-core-product/src" \
    "$CORE_DIR/crm-core-lead-api/src" \
    "$CORE_DIR/crm-core-lead/src" \
    "$CORE_DIR/crm-core-inquiry-api/src" \
    "$CORE_DIR/crm-core-inquiry/src" \
    "$CORE_DIR/crm-core-opportunity-api/src" \
    "$CORE_DIR/crm-core-opportunity/src" \
    "$CORE_DIR/crm-core-quotation-api/src" \
    "$CORE_DIR/crm-core-quotation/src" \
    "$CORE_DIR/crm-core-order-api/src" \
    "$CORE_DIR/crm-core-order/src" \
    "$CORE_DIR/crm-core-receipt-api/src" \
    "$CORE_DIR/crm-core-receipt/src" \
    "$CORE_DIR/crm-core-activity-api/src" \
    "$CORE_DIR/crm-core-activity/src" \
    "$CORE_DIR/crm-core-statistics/src" \
    "$CORE_DIR/crm-core-mail/src" \
    "$CORE_DIR/crm-core-composition/src" \
    "$CORE_DIR/crm-core-server/src"; then
    echo "错误：发现禁用的生硬翻译腔或抽象黑话词汇，请改用平实的中文工程师表述。" >&2
    exit 1
fi

echo "==> [2/2] 运行 ArchUnit 架构边界、Java 25 & OOD 代码规范与模块装配检查..."
cd "$CORE_DIR"
./mvnw --batch-mode --no-transfer-progress test \
    -Dtest='*ArchitectureTest,DddPackageRulesTest,WebPackageRulesTest,CodeStyleAndOodConventionTest,ModuleAssemblyTest' \
    -Dsurefire.failIfNoSpecifiedTests=false

echo "==> 代码风格、面向对象设计规范与架构边界检查全部通过！"

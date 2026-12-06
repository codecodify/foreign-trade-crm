import { zodResolver } from '@hookform/resolvers/zod';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import type { ColumnDef } from '@tanstack/react-table';
import {
  AlertTriangle,
  Calculator,
  CheckCircle2,
  Layers,
  Pencil,
  Plus,
  Trash2,
  Upload,
} from 'lucide-react';
import { useMemo, useState } from 'react';
import { Controller, useForm } from 'react-hook-form';
import { toast } from 'sonner';
import { z } from 'zod';
import { ConfirmDialog } from '@/components/common/ConfirmDialog';
import { CsvImportDialog } from '@/components/common/CsvImportDialog';
import { DataTable } from '@/components/common/DataTable';
import { FilterBar } from '@/components/common/FilterBar';
import { PageHeader } from '@/components/common/PageHeader';
import { StatusBadge } from '@/components/common/StatusBadge';
import { TreeSelect } from '@/components/common/TreeSelect';
import { Button } from '@/components/ui/button';
import { Card, CardContent } from '@/components/ui/card';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { ScrollArea } from '@/components/ui/scroll-area';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import { Textarea } from '@/components/ui/textarea';
import { buildPatchPayload } from '@/core/api/patch';
import { useAuthStore } from '@/core/auth/auth-store';
import { hasPermission } from '@/core/auth/permission';
import { COMMON_CURRENCIES, formatDecimal } from '@/core/utils/format';
import { flattenTree } from '@/core/utils/tree';
import { cn } from '@/lib/utils';
import { productApi } from './api';
import { validatePriceTiers, type PriceTierDraft } from './price-tiers';
import type { ProductCategoryTreeNode, ProductItem, QuotePriceEvaluation } from './types';

const productSchema = z.object({
  sku: z.string().trim().min(1, '请输入 SKU 编码').max(64),
  name: z.string().trim().min(1, '请输入中文品名').max(128),
  nameEn: z.string().max(255).optional().or(z.literal('')),
  categoryId: z.string().min(1, '请选择所属产品分类'),
  unit: z.string().max(32).optional().or(z.literal('')),
  moq: z.coerce.number().int().min(1, 'MOQ 至少为 1'),
  spec: z.string().max(255).optional().or(z.literal('')),
  hsCode: z.string().max(32).optional().or(z.literal('')),
  currency: z.string().trim().min(3).max(8),
  basePrice: z.coerce.number().positive('基准单价必须大于 0'),
  floorPrice: z.string().optional().or(z.literal('')),
  costPrice: z.string().optional().or(z.literal('')),
  status: z.coerce.number().int(),
  remark: z.string().max(1000).optional().or(z.literal('')),
});

type ProductFormValues = z.infer<typeof productSchema>;

interface TierRowDraft {
  minQuantity: string;
  maxQuantity: string;
  unitPrice: string;
}

export function ProductCatalogPage() {
  const queryClient = useQueryClient();
  const perms = useAuthStore((s) => s.userInfo?.permissions);

  const canCreate = hasPermission(perms, 'product:product:create');
  const canUpdate = hasPermission(perms, 'product:product:update');
  const canDelete = hasPermission(perms, 'product:product:delete');
  const canViewCost = hasPermission(perms, 'product:price:view-cost');
  const canImport = hasPermission(perms, 'product:product:import');

  const [importOpen, setImportOpen] = useState(false);

  const [pageNo, setPageNo] = useState(1);
  const [pageSize, setPageSize] = useState(10);
  const [selectedCategoryId, setSelectedCategoryId] = useState<string | null>(null);
  const [statusFilter, setStatusFilter] = useState<'ALL' | '0' | '1'>('ALL');
  const [keyword, setKeyword] = useState('');

  // 新建/编辑产品弹窗
  const [dialogOpen, setDialogOpen] = useState(false);
  const [editing, setEditing] = useState<ProductItem | null>(null);
  const [initialPatchSnapshot, setInitialPatchSnapshot] = useState<Record<
    string,
    unknown
  > | null>(null);
  const [createTiers, setCreateTiers] = useState<TierRowDraft[]>([]);

  // 独立阶梯价编辑弹窗
  const [tierTarget, setTierTarget] = useState<ProductItem | null>(null);
  const [tierDrafts, setTierDrafts] = useState<TierRowDraft[]>([]);

  // 实时报价试算弹窗
  const [evalTarget, setEvalTarget] = useState<ProductItem | null>(null);
  const [evalQty, setEvalQty] = useState('100');
  const [evalQuotedPrice, setEvalQuotedPrice] = useState('');
  const [evalResult, setEvalResult] = useState<QuotePriceEvaluation | null>(null);

  const [deleting, setDeleting] = useState<ProductItem | null>(null);

  const { data: categoryTree = [] } = useQuery({
    queryKey: ['product', 'category', 'tree', 'ALL'],
    queryFn: () => productApi.getCategoryTree(),
  });
  const flatCategories = useMemo(
    () => flattenTree<ProductCategoryTreeNode>(categoryTree),
    [categoryTree],
  );

  const { data: productPage, isLoading } = useQuery({
    queryKey: [
      'product',
      'catalog',
      'page',
      pageNo,
      pageSize,
      selectedCategoryId,
      statusFilter,
      keyword,
    ],
    queryFn: () =>
      productApi.pageProducts({
        pageNo,
        pageSize,
        categoryId: selectedCategoryId ?? undefined,
        status: statusFilter === 'ALL' ? undefined : Number(statusFilter),
        keyword: keyword.trim() || undefined,
      }),
  });

  const form = useForm<ProductFormValues>({
    resolver: zodResolver(productSchema),
    defaultValues: {
      sku: '',
      name: '',
      nameEn: '',
      categoryId: '',
      unit: 'PCS',
      moq: 1,
      spec: '',
      hsCode: '',
      currency: 'USD',
      basePrice: 0,
      floorPrice: '',
      costPrice: '',
      status: 0,
      remark: '',
    },
  });

  const invalidateProducts = () => {
    void queryClient.invalidateQueries({ queryKey: ['product', 'catalog'] });
  };

  const parseTiersFromDrafts = (rows: TierRowDraft[]): PriceTierDraft[] =>
    rows
      .filter((r) => r.minQuantity.trim() || r.unitPrice.trim())
      .map((r) => ({
        minQuantity: Number(r.minQuantity),
        maxQuantity: r.maxQuantity.trim() ? Number(r.maxQuantity) : null,
        unitPrice: Number(r.unitPrice),
      }));

  const createMutation = useMutation({
    mutationFn: ({
      vals,
      tiers,
    }: {
      vals: ProductFormValues;
      tiers: PriceTierDraft[];
    }) =>
      productApi.createProduct({
        sku: vals.sku.trim().toUpperCase(),
        name: vals.name.trim(),
        nameEn: vals.nameEn?.trim() || undefined,
        categoryId: vals.categoryId,
        unit: vals.unit?.trim() || 'PCS',
        moq: vals.moq,
        spec: vals.spec?.trim() || undefined,
        hsCode: vals.hsCode?.trim() || undefined,
        currency: vals.currency.trim().toUpperCase(),
        basePrice: vals.basePrice,
        floorPrice:
          canViewCost && vals.floorPrice?.trim() ? Number(vals.floorPrice) : undefined,
        costPrice:
          canViewCost && vals.costPrice?.trim() ? Number(vals.costPrice) : undefined,
        status: vals.status,
        remark: vals.remark?.trim() || undefined,
        priceTiers: tiers.length > 0 ? tiers : undefined,
      }),
    onSuccess: () => {
      toast.success('产品建档成功');
      setDialogOpen(false);
      invalidateProducts();
    },
  });

  const updateMutation = useMutation({
    mutationFn: (payload: Record<string, unknown> & { id: string }) =>
      productApi.updateProduct(payload),
    onSuccess: (res) => {
      toast.success(res.success ? '产品信息已更新' : '未检测到字段变更');
      setDialogOpen(false);
      setEditing(null);
      setInitialPatchSnapshot(null);
      invalidateProducts();
    },
  });

  const replaceTiersMutation = useMutation({
    mutationFn: ({ productId, tiers }: { productId: string; tiers: PriceTierDraft[] }) =>
      productApi.replacePriceTiers({ productId, priceTiers: tiers }),
    onSuccess: () => {
      toast.success('阶梯定价已保存');
      setTierTarget(null);
      invalidateProducts();
    },
  });

  const evaluateMutation = useMutation({
    mutationFn: () =>
      productApi.evaluatePrice({
        productId: evalTarget!.id,
        quantity: Number(evalQty),
        quotedUnitPrice: Number(evalQuotedPrice),
      }),
    onSuccess: (res) => setEvalResult(res),
  });

  const deleteMutation = useMutation({
    mutationFn: (id: string) => productApi.deleteProduct(id),
    onSuccess: () => {
      toast.success('产品已删除');
      setDeleting(null);
      invalidateProducts();
    },
  });

  const openCreate = () => {
    setEditing(null);
    setInitialPatchSnapshot(null);
    setCreateTiers([]);
    form.reset({
      sku: '',
      name: '',
      nameEn: '',
      categoryId: selectedCategoryId ?? flatCategories[0]?.node.id ?? '',
      unit: 'PCS',
      moq: 1,
      spec: '',
      hsCode: '',
      currency: 'USD',
      basePrice: 100,
      floorPrice: '',
      costPrice: '',
      status: 0,
      remark: '',
    });
    setDialogOpen(true);
  };

  const openEdit = async (row: ProductItem) => {
    try {
      const detail = await productApi.getProduct(row.id);
      const snapshot: Record<string, unknown> = {
        sku: detail.sku,
        name: detail.name,
        nameEn: detail.nameEn ?? '',
        categoryId: detail.categoryId,
        unit: detail.unit ?? '',
        moq: detail.moq,
        spec: detail.spec ?? '',
        hsCode: detail.hsCode ?? '',
        currency: detail.currency,
        basePrice: detail.basePrice,
        floorPrice: detail.floorPrice,
        costPrice: detail.costPrice,
        status: detail.status,
        remark: detail.remark ?? '',
      };
      setEditing(detail);
      setInitialPatchSnapshot(snapshot);
      form.reset({
        sku: detail.sku,
        name: detail.name,
        nameEn: detail.nameEn ?? '',
        categoryId: detail.categoryId,
        unit: detail.unit ?? 'PCS',
        moq: detail.moq,
        spec: detail.spec ?? '',
        hsCode: detail.hsCode ?? '',
        currency: detail.currency,
        basePrice: detail.basePrice,
        floorPrice: detail.floorPrice != null ? String(detail.floorPrice) : '',
        costPrice: detail.costPrice != null ? String(detail.costPrice) : '',
        status: detail.status,
        remark: detail.remark ?? '',
      });
      setDialogOpen(true);
    } catch {
      // handled globally
    }
  };

  const openTierModal = (item: ProductItem) => {
    setTierTarget(item);
    setTierDrafts(
      item.priceTiers.map((t) => ({
        minQuantity: String(t.minQuantity),
        maxQuantity: t.maxQuantity != null ? String(t.maxQuantity) : '',
        unitPrice: String(t.unitPrice),
      })),
    );
  };

  const openEvaluateModal = (item: ProductItem) => {
    setEvalTarget(item);
    setEvalQty(String(Math.max(1, item.moq)));
    setEvalQuotedPrice(String(item.basePrice));
    setEvalResult(null);
  };

  const onSubmit = (vals: ProductFormValues) => {
    if (!editing || !initialPatchSnapshot) {
      const parsedTiers = parseTiersFromDrafts(createTiers);
      const tierCheck = validatePriceTiers(parsedTiers);
      if (!tierCheck.valid) {
        toast.error(tierCheck.error || '阶梯定价配置不合法');
        return;
      }
      createMutation.mutate({ vals, tiers: tierCheck.sorted });
      return;
    }

    const currentPatch: Record<string, unknown> = {
      sku: vals.sku.trim().toUpperCase(),
      name: vals.name.trim(),
      nameEn: vals.nameEn?.trim() ?? '',
      categoryId: vals.categoryId,
      unit: vals.unit?.trim() ?? '',
      moq: vals.moq,
      spec: vals.spec?.trim() ?? '',
      hsCode: vals.hsCode?.trim() ?? '',
      currency: vals.currency.trim().toUpperCase(),
      basePrice: vals.basePrice,
      floorPrice: vals.floorPrice?.trim() ? Number(vals.floorPrice) : null,
      costPrice: vals.costPrice?.trim() ? Number(vals.costPrice) : null,
      status: vals.status,
      remark: vals.remark?.trim() ?? '',
    };

    const payload = buildPatchPayload(editing.id, initialPatchSnapshot, currentPatch, {
      nullableFields: [
        'nameEn',
        'unit',
        'spec',
        'hsCode',
        'floorPrice',
        'costPrice',
        'remark',
      ],
      omitFields: canViewCost ? [] : ['floorPrice', 'costPrice'],
    });
    if (Object.keys(payload).length <= 1) {
      toast.info('未修改任何字段');
      setDialogOpen(false);
      return;
    }
    updateMutation.mutate(payload);
  };

  const handleSaveTiers = () => {
    if (!tierTarget) return;
    const parsed = parseTiersFromDrafts(tierDrafts);
    const check = validatePriceTiers(parsed);
    if (!check.valid) {
      toast.error(check.error || '阶梯价格校验失败');
      return;
    }
    replaceTiersMutation.mutate({ productId: tierTarget.id, tiers: check.sorted });
  };

  const columns: ColumnDef<ProductItem, unknown>[] = [
    {
      accessorKey: 'sku',
      header: 'SKU / 品名',
      cell: ({ row }) => (
        <div className="max-w-[172px]">
          <div className="flex items-center gap-1.5">
            <code className="rounded bg-surface-subtle px-1.5 py-0.5 font-mono text-xs font-semibold text-foreground">
              {row.original.sku}
            </code>
          </div>
          <div className="mt-0.5 text-sm font-medium text-foreground truncate">
            {row.original.name}
          </div>
          {row.original.nameEn && (
            <div className="text-xs text-foreground-subtle truncate">
              {row.original.nameEn}
            </div>
          )}
        </div>
      ),
    },
    {
      accessorKey: 'categoryName',
      header: '分类 / 规格',
      cell: ({ row }) => (
        <div className="text-xs">
          <div className="max-w-[136px] truncate text-foreground">
            {row.original.categoryName || '—'}
          </div>
          <div className="mt-0.5 whitespace-nowrap font-mono text-[11px] tabular-nums text-foreground-subtle">
            MOQ {row.original.moq} {row.original.unit || 'PCS'}
            {row.original.hsCode ? ` · ${row.original.hsCode}` : ''}
          </div>
        </div>
      ),
    },
    {
      id: 'pricing',
      header: '基准价 / 阶梯',
      cell: ({ row }) => (
        <div className="space-y-0.5 whitespace-nowrap">
          <div className="font-mono text-xs font-semibold tabular-nums text-foreground">
            {row.original.currency} {formatDecimal(row.original.basePrice, 2)}
          </div>
          <div className="text-[11px] text-foreground-subtle">
            {row.original.priceTiers.length > 0
              ? `${row.original.priceTiers.length} 档阶梯价`
              : '未设阶梯'}
          </div>
        </div>
      ),
    },
    ...(canViewCost
      ? ([
          {
            id: 'floorCost',
            header: '底价 / 成本价',
            cell: ({ row }) => (
              <div className="space-y-0.5 whitespace-nowrap font-mono text-xs tabular-nums">
                <div className="text-warning">
                  底：{row.original.floorPrice != null ? formatDecimal(row.original.floorPrice, 2) : '—'}
                </div>
                <div className="text-foreground-subtle">
                  成：{row.original.costPrice != null ? formatDecimal(row.original.costPrice, 2) : '—'}
                </div>
              </div>
            ),
          },
        ] satisfies ColumnDef<ProductItem, unknown>[])
      : []),
    {
      accessorKey: 'status',
      header: '状态',
      cell: ({ row }) => (
        <StatusBadge
          label={row.original.status === 0 ? '上架' : '下架'}
          tone={row.original.status === 0 ? 'success' : 'default'}
        />
      ),
    },
    {
      id: 'actions',
      header: () => <div className="text-right">操作</div>,
      cell: ({ row }) => {
        const p = row.original;
        return (
          <div className="flex items-center justify-end gap-0.5 whitespace-nowrap">
            <Button
              variant="ghost"
              size="sm"
              className="h-7 gap-1 px-1.5 text-xs"
              onClick={() => openEvaluateModal(p)}
            >
              <Calculator className="h-3.5 w-3.5" />
              试算
            </Button>
            {canUpdate && (
              <Button
                variant="ghost"
                size="sm"
                title="维护阶梯定价"
                className="h-7 gap-1 px-1.5 text-xs"
                onClick={() => openTierModal(p)}
              >
                <Layers className="h-3.5 w-3.5" />
                阶梯
              </Button>
            )}
            {canUpdate && (
              <Button variant="ghost" size="iconSm" title="编辑" onClick={() => void openEdit(p)}>
                <Pencil className="h-3.5 w-3.5" />
              </Button>
            )}
            {canDelete && (
              <Button
                variant="ghost"
                size="iconSm"
                title="删除"
                className="text-danger hover:text-danger"
                onClick={() => setDeleting(p)}
              >
                <Trash2 className="h-3.5 w-3.5" />
              </Button>
            )}
          </div>
        );
      },
    },
  ];

  return (
    <div className="space-y-4">
      <PageHeader
        title="产品档案"
        description="外贸产品主数据、中英文品名与 HS Code、数量阶梯定价及报价底价试算（底价/成本价按角色权限隔离）"
        actions={
          <div className="flex items-center gap-2">
            {canImport && (
              <Button variant="outline" onClick={() => setImportOpen(true)}>
                <Upload className="h-4 w-4" />
                批量导入
              </Button>
            )}
            {canCreate && (
              <Button onClick={openCreate}>
                <Plus className="h-4 w-4" />
                新建产品
              </Button>
            )}
          </div>
        }
      />

      <div className="grid grid-cols-1 gap-3 lg:grid-cols-[168px_minmax(0,1fr)]">
        {/* 左侧产品分类筛选 */}
        <Card className="h-fit">
          <CardContent className="p-3">
            <div className="mb-2 px-2 text-xs font-semibold text-foreground-muted">
              按产品分类筛选
            </div>
            <ScrollArea className="max-h-[520px]">
              <div className="space-y-0.5">
                <button
                  type="button"
                  onClick={() => {
                    setSelectedCategoryId(null);
                    setPageNo(1);
                  }}
                  className={cn(
                    'flex w-full items-center rounded-lg px-2.5 py-1.5 text-left text-xs transition-colors cursor-pointer',
                    selectedCategoryId === null
                      ? 'bg-primary-soft text-primary-text font-medium'
                      : 'text-foreground-muted hover:bg-surface-subtle',
                  )}
                >
                  全部分类
                </button>
                {flatCategories.map(({ node, depth }) => (
                  <button
                    key={node.id}
                    type="button"
                    onClick={() => {
                      setSelectedCategoryId(node.id);
                      setPageNo(1);
                    }}
                    style={{ paddingLeft: `${10 + depth * 14}px` }}
                    className={cn(
                      'flex w-full items-center rounded-lg pr-2.5 py-1.5 text-left text-xs transition-colors cursor-pointer truncate',
                      selectedCategoryId === node.id
                        ? 'bg-primary-soft text-primary-text font-medium'
                        : 'text-foreground-muted hover:bg-surface-subtle',
                    )}
                  >
                    <span className="truncate">{node.name}</span>
                  </button>
                ))}
              </div>
            </ScrollArea>
          </CardContent>
        </Card>

        <div className="min-w-0 space-y-3">
          <FilterBar
            keyword={keyword}
            onKeywordChange={(v) => {
              setKeyword(v);
              setPageNo(1);
            }}
            keywordPlaceholder="搜索 SKU、中英文品名或 HS Code..."
            onReset={() => {
              setKeyword('');
              setStatusFilter('ALL');
              setSelectedCategoryId(null);
              setPageNo(1);
            }}
          >
            <Select
              value={statusFilter}
              onValueChange={(v) => {
                setStatusFilter(v as 'ALL' | '0' | '1');
                setPageNo(1);
              }}
            >
              <SelectTrigger className="h-8 w-28 text-xs">
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value="ALL">全部状态</SelectItem>
                <SelectItem value="0">上架启用</SelectItem>
                <SelectItem value="1">下架停用</SelectItem>
              </SelectContent>
            </Select>
          </FilterBar>

          <DataTable
            data={productPage?.list ?? []}
            columns={columns}
            total={productPage?.total}
            pageNo={pageNo}
            pageSize={pageSize}
            onPageChange={setPageNo}
            onPageSizeChange={(s) => {
              setPageSize(s);
              setPageNo(1);
            }}
            loading={isLoading}
            getRowId={(r) => r.id}
            className="[&_th]:px-2.5 [&_td]:px-2.5"
          />
        </div>
      </div>

      {/* 新建 / 编辑产品弹窗 */}
      <Dialog open={dialogOpen} onOpenChange={setDialogOpen}>
        <DialogContent className="max-w-2xl p-0">
          <DialogHeader>
            <DialogTitle>{editing ? '编辑产品档案' : '新建外贸产品'}</DialogTitle>
            <DialogDescription>
              {canViewCost
                ? '当前角色具备底价与成本价维护权限（product:price:view-cost）。'
                : '底价与成本价字段仅授权管理角色可见与维护。'}
            </DialogDescription>
          </DialogHeader>

          <ScrollArea className="max-h-[72vh]">
            <form onSubmit={form.handleSubmit(onSubmit)} className="space-y-4 px-5 py-4">
              <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                <div className="space-y-1.5">
                  <Label htmlFor="p-sku">SKU 编码 *</Label>
                  <Input
                    id="p-sku"
                    placeholder="SP-550W-MONO"
                    className="font-mono uppercase"
                    {...form.register('sku')}
                  />
                  {form.formState.errors.sku && (
                    <p className="text-xs text-danger">{form.formState.errors.sku.message}</p>
                  )}
                </div>

                <div className="space-y-1.5">
                  <Label>所属产品分类 *</Label>
                  <Controller
                    control={form.control}
                    name="categoryId"
                    render={({ field }) => (
                      <TreeSelect
                        nodes={categoryTree}
                        value={field.value || null}
                        onChange={(v) => field.onChange(v ?? '')}
                        clearable={false}
                        placeholder="请选择产品分类"
                      />
                    )}
                  />
                  {form.formState.errors.categoryId && (
                    <p className="text-xs text-danger">
                      {form.formState.errors.categoryId.message}
                    </p>
                  )}
                </div>

                <div className="space-y-1.5">
                  <Label htmlFor="p-name">中文品名 *</Label>
                  <Input
                    id="p-name"
                    placeholder="例如：550W 单晶硅光伏组件"
                    {...form.register('name')}
                  />
                  {form.formState.errors.name && (
                    <p className="text-xs text-danger">{form.formState.errors.name.message}</p>
                  )}
                </div>

                <div className="space-y-1.5">
                  <Label htmlFor="p-name-en">英文品名（报价单 / PI 展示）</Label>
                  <Input
                    id="p-name-en"
                    placeholder="550W Mono Solar Panel"
                    {...form.register('nameEn')}
                  />
                </div>

                <div className="space-y-1.5">
                  <Label htmlFor="p-spec">规格型号</Label>
                  <Input id="p-spec" placeholder="2278×1134×35mm" {...form.register('spec')} />
                </div>

                <div className="space-y-1.5">
                  <Label htmlFor="p-hs">海关编码 (HS Code)</Label>
                  <Input
                    id="p-hs"
                    placeholder="8541430000"
                    className="font-mono"
                    {...form.register('hsCode')}
                  />
                </div>

                <div className="grid grid-cols-2 gap-2">
                  <div className="space-y-1.5">
                    <Label htmlFor="p-unit">计量单位</Label>
                    <Input id="p-unit" placeholder="PCS / SET" {...form.register('unit')} />
                  </div>
                  <div className="space-y-1.5">
                    <Label htmlFor="p-moq">MOQ 起订量</Label>
                    <Input id="p-moq" type="number" min={1} {...form.register('moq')} />
                  </div>
                </div>

                <div className="grid grid-cols-2 gap-2">
                  <div className="space-y-1.5">
                    <Label>定价币种</Label>
                    <Controller
                      control={form.control}
                      name="currency"
                      render={({ field }) => (
                        <Select value={field.value} onValueChange={field.onChange}>
                          <SelectTrigger>
                            <SelectValue />
                          </SelectTrigger>
                          <SelectContent>
                            {COMMON_CURRENCIES.map((c) => (
                              <SelectItem key={c.code} value={c.code}>
                                {c.code}
                              </SelectItem>
                            ))}
                          </SelectContent>
                        </Select>
                      )}
                    />
                  </div>
                  <div className="space-y-1.5">
                    <Label htmlFor="p-base">基准销售单价 *</Label>
                    <Input
                      id="p-base"
                      type="number"
                      step="0.0001"
                      {...form.register('basePrice')}
                    />
                  </div>
                </div>

                {canViewCost && (
                  <>
                    <div className="space-y-1.5">
                      <Label htmlFor="p-floor">销售底价（低于则触发报价审批）</Label>
                      <Input
                        id="p-floor"
                        type="number"
                        step="0.0001"
                        placeholder="留空不设底价红线"
                        {...form.register('floorPrice')}
                      />
                    </div>
                    <div className="space-y-1.5">
                      <Label htmlFor="p-cost">核算成本价</Label>
                      <Input
                        id="p-cost"
                        type="number"
                        step="0.0001"
                        placeholder="可选"
                        {...form.register('costPrice')}
                      />
                    </div>
                  </>
                )}

                <div className="space-y-1.5">
                  <Label>上架状态</Label>
                  <Controller
                    control={form.control}
                    name="status"
                    render={({ field }) => (
                      <Select
                        value={String(field.value)}
                        onValueChange={(v) => field.onChange(Number(v))}
                      >
                        <SelectTrigger>
                          <SelectValue />
                        </SelectTrigger>
                        <SelectContent>
                          <SelectItem value="0">上架启用</SelectItem>
                          <SelectItem value="1">下架停用</SelectItem>
                        </SelectContent>
                      </Select>
                    )}
                  />
                </div>
              </div>

              {!editing && (
                <div className="space-y-2.5 rounded-xl border border-border bg-surface-subtle/40 p-3.5">
                  <div className="flex items-center justify-between">
                    <span className="text-xs font-semibold text-foreground">
                      数量阶梯定价（可选）
                    </span>
                    <Button
                      type="button"
                      size="sm"
                      variant="outline"
                      onClick={() =>
                        setCreateTiers((prev) => [
                          ...prev,
                          { minQuantity: '1', maxQuantity: '', unitPrice: '' },
                        ])
                      }
                    >
                      <Plus className="h-3.5 w-3.5" />
                      添加阶梯
                    </Button>
                  </div>
                  {createTiers.map((row, idx) => (
                    <div key={idx} className="grid grid-cols-[1fr_1fr_1fr_auto] gap-2 items-center">
                      <Input
                        type="number"
                        min={1}
                        placeholder="起始数量"
                        value={row.minQuantity}
                        onChange={(e) =>
                          setCreateTiers((prev) =>
                            prev.map((it, i) =>
                              i === idx ? { ...it, minQuantity: e.target.value } : it,
                            ),
                          )
                        }
                        className="h-8 text-xs tabular-nums"
                      />
                      <Input
                        type="number"
                        min={1}
                        placeholder="上限（留空=∞）"
                        value={row.maxQuantity}
                        onChange={(e) =>
                          setCreateTiers((prev) =>
                            prev.map((it, i) =>
                              i === idx ? { ...it, maxQuantity: e.target.value } : it,
                            ),
                          )
                        }
                        className="h-8 text-xs tabular-nums"
                      />
                      <Input
                        type="number"
                        step="0.0001"
                        placeholder="阶梯单价"
                        value={row.unitPrice}
                        onChange={(e) =>
                          setCreateTiers((prev) =>
                            prev.map((it, i) =>
                              i === idx ? { ...it, unitPrice: e.target.value } : it,
                            ),
                          )
                        }
                        className="h-8 text-xs tabular-nums"
                      />
                      <Button
                        type="button"
                        variant="ghost"
                        size="iconSm"
                        className="text-danger"
                        onClick={() =>
                          setCreateTiers((prev) => prev.filter((_, i) => i !== idx))
                        }
                      >
                        <Trash2 className="h-3.5 w-3.5" />
                      </Button>
                    </div>
                  ))}
                </div>
              )}

              <div className="space-y-1.5">
                <Label htmlFor="p-remark">备注</Label>
                <Textarea id="p-remark" rows={2} {...form.register('remark')} />
              </div>

              <DialogFooter className="-mx-5 -mb-4 mt-4">
                <Button type="button" variant="outline" onClick={() => setDialogOpen(false)}>
                  取消
                </Button>
                <Button
                  type="submit"
                  disabled={createMutation.isPending || updateMutation.isPending}
                >
                  保存
                </Button>
              </DialogFooter>
            </form>
          </ScrollArea>
        </DialogContent>
      </Dialog>

      {/* 阶梯定价维护弹窗 */}
      <Dialog open={Boolean(tierTarget)} onOpenChange={(open) => !open && setTierTarget(null)}>
        <DialogContent className="max-w-lg p-0">
          <DialogHeader>
            <DialogTitle>
              配置数量阶梯定价 · {tierTarget?.sku}
            </DialogTitle>
            <DialogDescription>
              阶梯区间不可重叠；最高一档上限留空表示无限量，保存后会替换当前产品的全部阶梯价。
            </DialogDescription>
          </DialogHeader>

          <div className="space-y-3 px-5 py-4">
            <div className="flex items-center justify-between text-xs text-foreground-muted">
              <span>
                基准价：{tierTarget?.currency}{' '}
                {tierTarget ? formatDecimal(tierTarget.basePrice, 2) : ''}
              </span>
              <Button
                type="button"
                size="sm"
                variant="outline"
                onClick={() =>
                  setTierDrafts((prev) => [
                    ...prev,
                    { minQuantity: '', maxQuantity: '', unitPrice: '' },
                  ])
                }
              >
                <Plus className="h-3.5 w-3.5" />
                新增阶梯
              </Button>
            </div>

            {tierDrafts.length === 0 ? (
              <p className="py-6 text-center text-xs text-foreground-subtle">
                暂未配置阶梯价，报价时将默认使用基准单价
              </p>
            ) : (
              <div className="space-y-2">
                {tierDrafts.map((row, idx) => (
                  <div key={idx} className="grid grid-cols-[1fr_1fr_1fr_auto] gap-2 items-center">
                    <Input
                      type="number"
                      min={1}
                      placeholder="起始数量 (>=1)"
                      value={row.minQuantity}
                      onChange={(e) =>
                        setTierDrafts((prev) =>
                          prev.map((it, i) =>
                            i === idx ? { ...it, minQuantity: e.target.value } : it,
                          ),
                        )
                      }
                      className="h-8 text-xs tabular-nums"
                    />
                    <Input
                      type="number"
                      min={1}
                      placeholder="上限 (留空=∞)"
                      value={row.maxQuantity}
                      onChange={(e) =>
                        setTierDrafts((prev) =>
                          prev.map((it, i) =>
                            i === idx ? { ...it, maxQuantity: e.target.value } : it,
                          ),
                        )
                      }
                      className="h-8 text-xs tabular-nums"
                    />
                    <Input
                      type="number"
                      step="0.0001"
                      placeholder={`单价 (${tierTarget?.currency})`}
                      value={row.unitPrice}
                      onChange={(e) =>
                        setTierDrafts((prev) =>
                          prev.map((it, i) =>
                            i === idx ? { ...it, unitPrice: e.target.value } : it,
                          ),
                        )
                      }
                      className="h-8 text-xs tabular-nums"
                    />
                    <Button
                      variant="ghost"
                      size="iconSm"
                      className="text-danger"
                      onClick={() =>
                        setTierDrafts((prev) => prev.filter((_, i) => i !== idx))
                      }
                    >
                      <Trash2 className="h-3.5 w-3.5" />
                    </Button>
                  </div>
                ))}
              </div>
            )}
          </div>

          <DialogFooter>
            <Button variant="outline" onClick={() => setTierTarget(null)}>
              取消
            </Button>
            <Button disabled={replaceTiersMutation.isPending} onClick={handleSaveTiers}>
              {replaceTiersMutation.isPending ? '保存中...' : '保存阶梯价'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 实时报价试算弹窗 */}
      <Dialog open={Boolean(evalTarget)} onOpenChange={(open) => !open && setEvalTarget(null)}>
        <DialogContent className="max-w-md p-0">
          <DialogHeader>
            <DialogTitle className="flex items-center gap-2">
              <Calculator className="h-4 w-4 text-primary-text" />
              报价红线试算 · {evalTarget?.sku}
            </DialogTitle>
            <DialogDescription>
              根据采购数量匹配阶梯建议单价，并校验是否低于 MOQ 或产品销售底价（不泄露底价数值）。
            </DialogDescription>
          </DialogHeader>

          <div className="space-y-4 px-5 py-4">
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1.5">
                <Label>拟采购数量（MOQ：{evalTarget?.moq}）</Label>
                <Input
                  type="number"
                  min={1}
                  value={evalQty}
                  onChange={(e) => setEvalQty(e.target.value)}
                  className="tabular-nums"
                />
              </div>
              <div className="space-y-1.5">
                <Label>拟报单价（{evalTarget?.currency}）</Label>
                <Input
                  type="number"
                  step="0.0001"
                  value={evalQuotedPrice}
                  onChange={(e) => setEvalQuotedPrice(e.target.value)}
                  className="tabular-nums"
                />
              </div>
            </div>

            {evalResult && (
              <div className="space-y-2.5 rounded-xl border border-border bg-surface-subtle/50 p-3.5 text-xs">
                <div className="flex items-center justify-between">
                  <span className="text-foreground-muted">阶梯建议单价</span>
                  <span className="font-mono font-semibold text-foreground tabular-nums">
                    {evalResult.currency} {formatDecimal(evalResult.recommendedUnitPrice, 2)}
                  </span>
                </div>
                <div className="flex flex-wrap gap-2 pt-1">
                  {evalResult.belowMoq ? (
                    <StatusBadge label={`低于起订量 MOQ (${evalResult.moq})`} tone="warning" />
                  ) : (
                    <StatusBadge label="满足起订量要求" tone="success" />
                  )}
                  {evalResult.belowFloorPrice ? (
                    <StatusBadge
                      label={
                        <span className="inline-flex items-center gap-1">
                          <AlertTriangle className="h-3 w-3" /> 低于销售底价（报价需审批）
                        </span>
                      }
                      tone="danger"
                      withDot={false}
                    />
                  ) : (
                    <StatusBadge
                      label={
                        <span className="inline-flex items-center gap-1">
                          <CheckCircle2 className="h-3 w-3" /> 高于底价红线
                        </span>
                      }
                      tone="success"
                      withDot={false}
                    />
                  )}
                </div>
              </div>
            )}
          </div>

          <DialogFooter>
            <Button variant="outline" onClick={() => setEvalTarget(null)}>
              关闭
            </Button>
            <Button
              disabled={
                evaluateMutation.isPending ||
                !Number(evalQty) ||
                Number(evalQuotedPrice) <= 0
              }
              onClick={() => evaluateMutation.mutate()}
            >
              {evaluateMutation.isPending ? '计算中...' : '立即试算'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <ConfirmDialog
        open={Boolean(deleting)}
        onOpenChange={(open) => !open && setDeleting(null)}
        title="确认删除产品"
        description={`确定要删除产品「${deleting?.sku} · ${deleting?.name}」吗？已被商机或报价单引用的产品无法删除。`}
        confirmLabel="确认删除"
        destructive
        loading={deleteMutation.isPending}
        onConfirm={() => {
          if (deleting) deleteMutation.mutate(deleting.id);
        }}
      />

      <CsvImportDialog
        open={importOpen}
        onOpenChange={setImportOpen}
        title="批量导入产品档案"
        description="按 SKU 查重、自动匹配已启用产品分类名称或编码；无底价查看权限的用户仅可导入基准报价"
        templateUrl="/admin-api/product/import/template"
        templateFilename="product-import-template.csv"
        previewUrl="/admin-api/product/import/preview"
        commitUrl="/admin-api/product/import/commit"
        columns={[
          { key: 'sku', label: 'SKU' },
          { key: 'name', label: '产品中文名' },
          { key: 'categoryName', label: '产品分类' },
          { key: 'currency', label: '币种' },
          { key: 'basePrice', label: '基准销售价' },
        ]}
        onImported={invalidateProducts}
      />
    </div>
  );
}

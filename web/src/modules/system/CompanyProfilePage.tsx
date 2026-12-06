import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Building2, ImagePlus, Landmark, Plus, Save, Trash2, X } from 'lucide-react';
import { useEffect, useRef, useState } from 'react';
import { toast } from 'sonner';
import { PageHeader } from '@/components/common/PageHeader';
import { StatusBadge } from '@/components/common/StatusBadge';
import { Button } from '@/components/ui/button';
import {
  Card,
  CardContent,
  CardDescription,
  CardHeader,
  CardTitle,
} from '@/components/ui/card';
import { Checkbox } from '@/components/ui/checkbox';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import { Skeleton } from '@/components/ui/skeleton';
import { Textarea } from '@/components/ui/textarea';
import { useAuthStore } from '@/core/auth/auth-store';
import { hasPermission } from '@/core/auth/permission';
import { COMMON_CURRENCIES } from '@/core/utils/format';
import { fileApi, useAuthenticatedFileUrl } from '@/modules/infra/fileApi';
import { companyApi, type CompanyBankAccount } from './companyApi';

interface BankDraftRow {
  localKey: string;
  id?: string;
  currency: string;
  accountLabel: string;
  beneficiaryName: string;
  bankName: string;
  bankAddress: string;
  accountNo: string;
  swiftCode: string;
  iban: string;
  isDefault: boolean;
  sort: number;
  remark: string;
}

function toDraftRow(item: CompanyBankAccount, idx: number): BankDraftRow {
  return {
    localKey: item.id || `bank-${idx}`,
    id: item.id,
    currency: item.currency || 'USD',
    accountLabel: item.accountLabel || '',
    beneficiaryName: item.beneficiaryName || '',
    bankName: item.bankName || '',
    bankAddress: item.bankAddress ?? '',
    accountNo: item.accountNo || '',
    swiftCode: item.swiftCode ?? '',
    iban: item.iban ?? '',
    isDefault: item.isDefault,
    sort: item.sort ?? idx + 1,
    remark: item.remark ?? '',
  };
}

function createEmptyBankRow(index: number): BankDraftRow {
  return {
    localKey: `new-${Date.now()}-${index}`,
    currency: 'USD',
    accountLabel: '',
    beneficiaryName: '',
    bankName: '',
    bankAddress: '',
    accountNo: '',
    swiftCode: '',
    iban: '',
    isDefault: false,
    sort: index + 1,
    remark: '',
  };
}

export function CompanyProfilePage() {
  const queryClient = useQueryClient();
  const perms = useAuthStore((s) => s.userInfo?.permissions);
  const canUpdate = hasPermission(perms, 'system:company:update');

  const { data: profile, isLoading } = useQuery({
    queryKey: ['system', 'company-profile'],
    queryFn: () => companyApi.getCompanyProfile(),
  });

  const [companyName, setCompanyName] = useState('');
  const [companyNameEn, setCompanyNameEn] = useState('');
  const [address, setAddress] = useState('');
  const [addressEn, setAddressEn] = useState('');
  const [phone, setPhone] = useState('');
  const [email, setEmail] = useState('');
  const [website, setWebsite] = useState('');
  const [taxNo, setTaxNo] = useState('');
  const [logoFileId, setLogoFileId] = useState<string | null>(null);
  const [defaultPiTerms, setDefaultPiTerms] = useState('');
  const [bankRows, setBankRows] = useState<BankDraftRow[]>([]);
  const logoInputRef = useRef<HTMLInputElement | null>(null);
  const logoPreviewUrl = useAuthenticatedFileUrl(logoFileId);

  useEffect(() => {
    if (!profile) return;
    setCompanyName(profile.companyName ?? '');
    setCompanyNameEn(profile.companyNameEn ?? '');
    setAddress(profile.address ?? '');
    setAddressEn(profile.addressEn ?? '');
    setPhone(profile.phone ?? '');
    setEmail(profile.email ?? '');
    setWebsite(profile.website ?? '');
    setTaxNo(profile.taxNo ?? '');
    setLogoFileId(profile.logoFileId ?? null);
    setDefaultPiTerms(profile.defaultPiTerms ?? '');
    setBankRows(profile.bankAccounts.map(toDraftRow));
  }, [profile]);

  const logoUploadMutation = useMutation({
    mutationFn: (file: File) => fileApi.uploadFile(file, 'company_logo', '1'),
    onSuccess: (uploaded) => {
      setLogoFileId(uploaded.id);
      toast.success('Logo 已上传，请点击右上角「保存配置」应用到单据模板');
    },
  });

  const handleLogoFileSelect = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file) return;
    if (file.size > 2 * 1024 * 1024) {
      toast.error('企业 Logo 图片大小不能超过 2 MB');
      return;
    }
    logoUploadMutation.mutate(file);
  };

  const saveMutation = useMutation({
    mutationFn: () =>
      companyApi.updateCompanyProfile({
        companyName: companyName.trim() || null,
        companyNameEn: companyNameEn.trim() || null,
        address: address.trim() || null,
        addressEn: addressEn.trim() || null,
        phone: phone.trim() || null,
        email: email.trim() || null,
        website: website.trim() || null,
        taxNo: taxNo.trim() || null,
        logoFileId: logoFileId || null,
        defaultPiTerms: defaultPiTerms.trim() || null,
        bankAccounts: bankRows.map((row, idx) => ({
          id: row.id || undefined,
          currency: row.currency.trim().toUpperCase(),
          accountLabel: row.accountLabel.trim(),
          beneficiaryName: row.beneficiaryName.trim(),
          bankName: row.bankName.trim(),
          bankAddress: row.bankAddress.trim() || null,
          accountNo: row.accountNo.trim(),
          swiftCode: row.swiftCode.trim() || null,
          iban: row.iban.trim() || null,
          isDefault: row.isDefault,
          sort: Number.isFinite(row.sort) ? row.sort : idx + 1,
          remark: row.remark.trim() || null,
        })),
      }),
    onSuccess: (updated) => {
      toast.success('企业抬头与收款银行账户已保存');
      queryClient.setQueryData(['system', 'company-profile'], updated);
    },
  });

  const handleSave = () => {
    if (bankRows.length > 20) {
      toast.error('收款银行账户最多只能维护 20 个');
      return;
    }
    const defaultCurrencies = new Set<string>();
    for (const [i, row] of bankRows.entries()) {
      const curr = row.currency.trim().toUpperCase();
      if (!/^[A-Z]{3}$/.test(curr)) {
        toast.error(`第 ${i + 1} 个收款账户币种须为 3 位大写代码（如 USD、EUR）`);
        return;
      }
      if (
        !row.accountLabel.trim() ||
        !row.beneficiaryName.trim() ||
        !row.bankName.trim() ||
        !row.accountNo.trim()
      ) {
        toast.error(`第 ${i + 1} 个收款账户的简称、受益人、开户行和账号均不能为空`);
        return;
      }
      if (row.isDefault) {
        if (defaultCurrencies.has(curr)) {
          toast.error(`币种 ${curr} 存在多个默认收款账户，同一币种最多设一个默认账户`);
          return;
        }
        defaultCurrencies.add(curr);
      }
    }
    saveMutation.mutate();
  };

  const updateRow = (key: string, patch: Partial<BankDraftRow>) => {
    setBankRows((prev) =>
      prev.map((row) => (row.localKey === key ? { ...row, ...patch } : row)),
    );
  };

  const toggleDefaultCurrency = (targetKey: string, currency: string, checked: boolean) => {
    const normalized = currency.trim().toUpperCase();
    setBankRows((prev) =>
      prev.map((row) => {
        if (row.localKey === targetKey) {
          return { ...row, isDefault: checked };
        }
        if (checked && row.currency.trim().toUpperCase() === normalized) {
          return { ...row, isDefault: false };
        }
        return row;
      }),
    );
  };

  return (
    <div className="space-y-6">
      <PageHeader
        title="企业抬头与收款账户"
        description="维护外贸单据页眉抬头、默认形式发票 (PI) 商业条款及多币种收款银行账户，打印报价单与形式发票 (PI) 时自动带出"
        badge={
          !canUpdate && (
            <StatusBadge label="当前角色仅只读查看（需维护权限保存）" tone="default" withDot={false} />
          )
        }
        actions={
          canUpdate && (
            <Button onClick={handleSave} disabled={isLoading || saveMutation.isPending}>
              <Save className="h-4 w-4" />
              {saveMutation.isPending ? '保存中...' : '保存配置'}
            </Button>
          )
        }
      />

      {isLoading ? (
        <div className="space-y-4">
          <Skeleton className="h-64 w-full rounded-xl" />
          <Skeleton className="h-72 w-full rounded-xl" />
        </div>
      ) : (
        <div className="space-y-6">
          {/* 企业抬头与单据默认条款 */}
          <Card>
            <CardHeader>
              <CardTitle className="flex items-center gap-2">
                <Building2 className="h-4 w-4 text-primary-text" />
                企业单据抬头与默认 PI 条款
              </CardTitle>
              <CardDescription>
                用于报价单与形式发票 (Proforma Invoice) 页眉展示卖方中英文抬头、联系信息与默认条款
              </CardDescription>
            </CardHeader>
            <CardContent className="space-y-4">
              <div className="rounded-xl border border-border bg-surface-subtle/30 p-4">
                <div className="flex flex-wrap items-center justify-between gap-4">
                  <div className="flex items-center gap-4">
                    <div className="flex h-16 w-28 items-center justify-center overflow-hidden rounded-lg border border-dashed border-border bg-surface">
                      {logoPreviewUrl ? (
                        <img
                          src={logoPreviewUrl}
                          alt="企业单据 Logo"
                          className="max-h-14 max-w-full object-contain"
                        />
                      ) : (
                        <span className="text-[11px] text-foreground-subtle">未上传 Logo</span>
                      )}
                    </div>
                    <div className="space-y-1">
                      <div className="text-sm font-medium text-foreground">企业单据抬头 Logo</div>
                      <p className="text-xs text-foreground-muted">
                        支持 PNG / JPG / WEBP，不超过 2 MB；用于在报价单与形式发票 (PI) 打印页眉显示企业品牌标识
                      </p>
                    </div>
                  </div>
                  {canUpdate && (
                    <div className="flex items-center gap-2">
                      <input
                        ref={logoInputRef}
                        type="file"
                        accept=".png,.jpg,.jpeg,.webp,image/png,image/jpeg,image/webp"
                        className="hidden"
                        onChange={handleLogoFileSelect}
                      />
                      <Button
                        type="button"
                        variant="outline"
                        size="sm"
                        disabled={logoUploadMutation.isPending}
                        onClick={() => logoInputRef.current?.click()}
                      >
                        <ImagePlus className="h-4 w-4" />
                        {logoUploadMutation.isPending ? '上传中...' : '上传 Logo'}
                      </Button>
                      {logoFileId && (
                        <Button
                          type="button"
                          variant="ghost"
                          size="sm"
                          onClick={() => setLogoFileId(null)}
                        >
                          <X className="h-4 w-4" />
                          清除
                        </Button>
                      )}
                    </div>
                  )}
                </div>
              </div>

              <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
                <div className="space-y-1.5">
                  <Label htmlFor="cp-name-cn">企业中文名称</Label>
                  <Input
                    id="cp-name-cn"
                    disabled={!canUpdate}
                    value={companyName}
                    onChange={(e) => setCompanyName(e.target.value)}
                    placeholder="例如：苏州光储智能科技有限公司"
                    maxLength={200}
                  />
                </div>
                <div className="space-y-1.5">
                  <Label htmlFor="cp-name-en">企业英文名称 (Seller Name)</Label>
                  <Input
                    id="cp-name-en"
                    disabled={!canUpdate}
                    value={companyNameEn}
                    onChange={(e) => setCompanyNameEn(e.target.value)}
                    placeholder="e.g. Suzhou Solar Smart Tech Co., Ltd."
                    maxLength={200}
                  />
                </div>
                <div className="space-y-1.5">
                  <Label htmlFor="cp-addr-cn">中文地址</Label>
                  <Input
                    id="cp-addr-cn"
                    disabled={!canUpdate}
                    value={address}
                    onChange={(e) => setAddress(e.target.value)}
                    placeholder="中国江苏省苏州市工业园区星湖街..."
                    maxLength={500}
                  />
                </div>
                <div className="space-y-1.5">
                  <Label htmlFor="cp-addr-en">英文地址 (Office / Factory Address)</Label>
                  <Input
                    id="cp-addr-en"
                    disabled={!canUpdate}
                    value={addressEn}
                    onChange={(e) => setAddressEn(e.target.value)}
                    placeholder="No. 88 Xinghu Street, SIP, Suzhou, China"
                    maxLength={500}
                  />
                </div>
                <div className="space-y-1.5">
                  <Label htmlFor="cp-phone">联系电话</Label>
                  <Input
                    id="cp-phone"
                    disabled={!canUpdate}
                    value={phone}
                    onChange={(e) => setPhone(e.target.value)}
                    placeholder="+86-512-6666-8888"
                    maxLength={64}
                  />
                </div>
                <div className="space-y-1.5">
                  <Label htmlFor="cp-email">商务联系邮箱</Label>
                  <Input
                    id="cp-email"
                    disabled={!canUpdate}
                    value={email}
                    onChange={(e) => setEmail(e.target.value)}
                    placeholder="sales@company.example"
                    maxLength={128}
                  />
                </div>
                <div className="space-y-1.5">
                  <Label htmlFor="cp-website">企业官网</Label>
                  <Input
                    id="cp-website"
                    disabled={!canUpdate}
                    value={website}
                    onChange={(e) => setWebsite(e.target.value)}
                    placeholder="https://www.company.example"
                    maxLength={255}
                  />
                </div>
                <div className="space-y-1.5">
                  <Label htmlFor="cp-tax">税号 / 注册号 (VAT / USCI)</Label>
                  <Input
                    id="cp-tax"
                    disabled={!canUpdate}
                    value={taxNo}
                    onChange={(e) => setTaxNo(e.target.value)}
                    placeholder="91320500MAXXXXXX"
                    maxLength={100}
                  />
                </div>
              </div>

              <div className="space-y-1.5">
                <Label htmlFor="cp-terms">默认形式发票 (PI) 底部商业条款</Label>
                <Textarea
                  id="cp-terms"
                  rows={4}
                  disabled={!canUpdate}
                  value={defaultPiTerms}
                  onChange={(e) => setDefaultPiTerms(e.target.value)}
                  placeholder="例如：1. Payment Term: 30% T/T deposit in advance, 70% balance against copy of B/L.&#10;2. Production Lead Time: 15-20 working days upon receipt of deposit."
                  maxLength={4000}
                />
              </div>
            </CardContent>
          </Card>

          {/* 多币种收款银行账户 */}
          <Card>
            <CardHeader className="flex flex-row items-center justify-between space-y-0">
              <div>
                <CardTitle className="flex items-center gap-2">
                  <Landmark className="h-4 w-4 text-primary-text" />
                  多币种收款银行账户 ({bankRows.length}/20)
                </CardTitle>
                <CardDescription className="mt-1">
                  支持配置美元、欧元、人民币等离岸与在岸收款账户；打印报价单 / PI 时按报价币种自动匹配默认银行账号
                </CardDescription>
              </div>
              {canUpdate && (
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  disabled={bankRows.length >= 20}
                  onClick={() =>
                    setBankRows((prev) => [...prev, createEmptyBankRow(prev.length)])
                  }
                >
                  <Plus className="h-4 w-4" />
                  新增收款账户
                </Button>
              )}
            </CardHeader>
            <CardContent className="space-y-4">
              {bankRows.length === 0 ? (
                <div className="rounded-xl border border-dashed border-border p-8 text-center text-sm text-foreground-muted">
                  暂未配置收款银行账户。点击右上角「新增收款账户」，即可在正式打印 PI 时自动附带银行收款信息。
                </div>
              ) : (
                <div className="space-y-4">
                  {bankRows.map((row, idx) => (
                    <div
                      key={row.localKey}
                      className="rounded-xl border border-border bg-surface-subtle/30 p-4 space-y-3"
                    >
                      <div className="flex flex-wrap items-center justify-between gap-2 border-b border-border pb-2.5">
                        <div className="flex items-center gap-3">
                          <span className="text-xs font-semibold text-foreground-muted">
                            账户 #{idx + 1}
                          </span>
                          <label className="flex items-center gap-2 text-xs font-medium text-foreground cursor-pointer">
                            <Checkbox
                              checked={row.isDefault}
                              disabled={!canUpdate}
                              onCheckedChange={(checked) =>
                                toggleDefaultCurrency(row.localKey, row.currency, checked === true)
                              }
                            />
                            设为 {row.currency || '该币种'} 默认收款户
                          </label>
                        </div>
                        {canUpdate && (
                          <Button
                            type="button"
                            variant="ghost"
                            size="sm"
                            className="h-7 px-2 text-danger hover:text-danger"
                            onClick={() =>
                              setBankRows((prev) =>
                                prev.filter((item) => item.localKey !== row.localKey),
                              )
                            }
                          >
                            <Trash2 className="h-3.5 w-3.5" />
                            删除
                          </Button>
                        )}
                      </div>

                      <div className="grid grid-cols-1 gap-3 md:grid-cols-3">
                        <div className="space-y-1">
                          <Label className="text-xs">币种 *</Label>
                          <Select
                            value={row.currency}
                            disabled={!canUpdate}
                            onValueChange={(val) => updateRow(row.localKey, { currency: val })}
                          >
                            <SelectTrigger className="h-8 text-xs">
                              <SelectValue />
                            </SelectTrigger>
                            <SelectContent>
                              {COMMON_CURRENCIES.map((c) => (
                                <SelectItem key={c.code} value={c.code}>
                                  {c.label}
                                </SelectItem>
                              ))}
                              {!COMMON_CURRENCIES.some((c) => c.code === row.currency) && (
                                <SelectItem value={row.currency}>{row.currency}</SelectItem>
                              )}
                            </SelectContent>
                          </Select>
                        </div>
                        <div className="space-y-1">
                          <Label className="text-xs">账户简称 *</Label>
                          <Input
                            className="h-8 text-xs"
                            disabled={!canUpdate}
                            value={row.accountLabel}
                            onChange={(e) =>
                              updateRow(row.localKey, { accountLabel: e.target.value })
                            }
                            placeholder="例如：香港汇丰美元主户"
                            maxLength={100}
                          />
                        </div>
                        <div className="space-y-1">
                          <Label className="text-xs">排序值</Label>
                          <Input
                            type="number"
                            className="h-8 text-xs tabular-nums"
                            disabled={!canUpdate}
                            value={row.sort}
                            onChange={(e) =>
                              updateRow(row.localKey, { sort: Number(e.target.value) })
                            }
                          />
                        </div>
                        <div className="space-y-1">
                          <Label className="text-xs">受益人名称 (Beneficiary Name) *</Label>
                          <Input
                            className="h-8 text-xs"
                            disabled={!canUpdate}
                            value={row.beneficiaryName}
                            onChange={(e) =>
                              updateRow(row.localKey, { beneficiaryName: e.target.value })
                            }
                            placeholder="SUZHOU SOLAR TECH LIMITED"
                            maxLength={200}
                          />
                        </div>
                        <div className="space-y-1">
                          <Label className="text-xs">开户银行 (Bank Name) *</Label>
                          <Input
                            className="h-8 text-xs"
                            disabled={!canUpdate}
                            value={row.bankName}
                            onChange={(e) => updateRow(row.localKey, { bankName: e.target.value })}
                            placeholder="THE HONGKONG AND SHANGHAI BANKING CORPORATION LIMITED"
                            maxLength={200}
                          />
                        </div>
                        <div className="space-y-1">
                          <Label className="text-xs">银行账号 (Account No.) *</Label>
                          <Input
                            className="h-8 text-xs font-mono"
                            disabled={!canUpdate}
                            value={row.accountNo}
                            onChange={(e) =>
                              updateRow(row.localKey, { accountNo: e.target.value })
                            }
                            placeholder="808-123456-838"
                            maxLength={100}
                          />
                        </div>
                        <div className="space-y-1">
                          <Label className="text-xs">SWIFT / BIC</Label>
                          <Input
                            className="h-8 text-xs font-mono"
                            disabled={!canUpdate}
                            value={row.swiftCode}
                            onChange={(e) =>
                              updateRow(row.localKey, { swiftCode: e.target.value })
                            }
                            placeholder="HSBCHKHHHKH"
                            maxLength={32}
                          />
                        </div>
                        <div className="space-y-1">
                          <Label className="text-xs">IBAN（欧元区可选）</Label>
                          <Input
                            className="h-8 text-xs font-mono"
                            disabled={!canUpdate}
                            value={row.iban}
                            onChange={(e) => updateRow(row.localKey, { iban: e.target.value })}
                            placeholder="DE89370400440532013000"
                            maxLength={64}
                          />
                        </div>
                        <div className="space-y-1">
                          <Label className="text-xs">银行地址 (Bank Address)</Label>
                          <Input
                            className="h-8 text-xs"
                            disabled={!canUpdate}
                            value={row.bankAddress}
                            onChange={(e) =>
                              updateRow(row.localKey, { bankAddress: e.target.value })
                            }
                            placeholder="1 Queen's Road Central, Hong Kong"
                            maxLength={300}
                          />
                        </div>
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </CardContent>
          </Card>
        </div>
      )}
    </div>
  );
}

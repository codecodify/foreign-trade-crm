import { apiGet, apiPut } from '@/core/api/client';

export interface CompanyBankAccount {
  id: string;
  currency: string;
  accountLabel: string;
  beneficiaryName: string;
  bankName: string;
  bankAddress: string | null;
  accountNo: string;
  swiftCode: string | null;
  iban: string | null;
  isDefault: boolean;
  sort: number;
  remark: string | null;
}

export interface CompanyProfile {
  companyName: string | null;
  companyNameEn: string | null;
  address: string | null;
  addressEn: string | null;
  phone: string | null;
  email: string | null;
  website: string | null;
  taxNo: string | null;
  logoFileId: string | null;
  defaultPiTerms: string | null;
  bankAccounts: CompanyBankAccount[];
}

export interface CompanyBankAccountInput {
  id?: string;
  currency: string;
  accountLabel: string;
  beneficiaryName: string;
  bankName: string;
  bankAddress?: string | null;
  accountNo: string;
  swiftCode?: string | null;
  iban?: string | null;
  isDefault?: boolean;
  sort?: number;
  remark?: string | null;
}

export interface CompanyProfileUpdatePayload {
  companyName?: string | null;
  companyNameEn?: string | null;
  address?: string | null;
  addressEn?: string | null;
  phone?: string | null;
  email?: string | null;
  website?: string | null;
  taxNo?: string | null;
  logoFileId?: string | null;
  defaultPiTerms?: string | null;
  bankAccounts?: CompanyBankAccountInput[];
}

export const companyApi = {
  getCompanyProfile: () =>
    apiGet<CompanyProfile>('/admin-api/system/company/get'),
  updateCompanyProfile: (body: CompanyProfileUpdatePayload) =>
    apiPut<CompanyProfile>('/admin-api/system/company/update', body),
};

export function selectBankAccountForCurrency(
  accounts: readonly CompanyBankAccount[] | undefined,
  currency: string,
): CompanyBankAccount | null {
  if (!accounts || accounts.length === 0) {
    return null;
  }
  const target = currency.trim().toUpperCase();
  const sameCurrency = accounts.filter(
    (acc) => acc.currency.trim().toUpperCase() === target,
  );
  if (sameCurrency.length > 0) {
    return sameCurrency.find((acc) => acc.isDefault) ?? sameCurrency[0] ?? null;
  }
  return accounts.find((acc) => acc.isDefault) ?? accounts[0] ?? null;
}

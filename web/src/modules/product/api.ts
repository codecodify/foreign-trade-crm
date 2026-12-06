import { apiDelete, apiGet, apiPost, apiPut } from '@/core/api/client';
import type { IdResponse, MutationResponse, PageResponse } from '@/core/api/types';
import type {
  PriceTierItem,
  ProductCategoryDetail,
  ProductCategoryTreeNode,
  ProductItem,
  QuotePriceEvaluation,
} from './types';

export const productApi = {
  // 产品分类
  getCategoryTree: (params?: { status?: number }) =>
    apiGet<ProductCategoryTreeNode[]>('/admin-api/product/category/tree', params),
  getCategory: (id: string) =>
    apiGet<ProductCategoryDetail>('/admin-api/product/category/get', { id }),
  createCategory: (body: {
    parentId?: string;
    name: string;
    code: string;
    ownerUserId?: string | null;
    sort?: number;
    status?: number;
  }) => apiPost<IdResponse>('/admin-api/product/category/create', body),
  updateCategory: (body: Record<string, unknown> & { id: string }) =>
    apiPut<MutationResponse>('/admin-api/product/category/update', body),
  deleteCategory: (id: string) =>
    apiDelete<MutationResponse>(
      `/admin-api/product/category/delete?id=${encodeURIComponent(id)}`,
    ),

  // 产品档案与阶梯价
  pageProducts: (params: {
    pageNo?: number;
    pageSize?: number;
    categoryId?: string;
    status?: number;
    keyword?: string;
  }) => apiGet<PageResponse<ProductItem>>('/admin-api/product/page', params),
  getProduct: (id: string) =>
    apiGet<ProductItem>('/admin-api/product/get', { id }),
  createProduct: (body: {
    sku: string;
    name: string;
    nameEn?: string;
    categoryId: string;
    unit?: string;
    moq?: number;
    spec?: string;
    hsCode?: string;
    currency?: string;
    basePrice: number;
    floorPrice?: number | null;
    costPrice?: number | null;
    status?: number;
    remark?: string;
    priceTiers?: Pick<PriceTierItem, 'minQuantity' | 'maxQuantity' | 'unitPrice'>[];
  }) => apiPost<IdResponse>('/admin-api/product/create', body),
  updateProduct: (body: Record<string, unknown> & { id: string }) =>
    apiPut<MutationResponse>('/admin-api/product/update', body),
  replacePriceTiers: (body: {
    productId: string;
    priceTiers: Pick<PriceTierItem, 'minQuantity' | 'maxQuantity' | 'unitPrice'>[];
  }) => apiPut<MutationResponse>('/admin-api/product/replace-price-tiers', body),
  deleteProduct: (id: string) =>
    apiDelete<MutationResponse>(`/admin-api/product/delete?id=${encodeURIComponent(id)}`),
  evaluatePrice: (body: {
    productId: string;
    quantity: number;
    quotedUnitPrice: number;
  }) => apiPost<QuotePriceEvaluation>('/admin-api/product/evaluate-price', body),
};

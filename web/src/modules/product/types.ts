export interface ProductCategoryDetail {
  id: string;
  parentId: string;
  ancestors: string;
  name: string;
  code: string;
  ownerUserId: string | null;
  ownerUserName: string | null;
  sort: number;
  status: number;
  createTime: string;
}

export interface ProductCategoryTreeNode {
  id: string;
  parentId: string;
  name: string;
  code: string;
  ownerUserId: string | null;
  ownerUserName: string | null;
  sort: number;
  status: number;
  children: ProductCategoryTreeNode[];
}

export interface PriceTierItem {
  id?: string;
  productId?: string;
  minQuantity: number;
  maxQuantity: number | null;
  unitPrice: number;
}

export interface ProductItem {
  id: string;
  sku: string;
  name: string;
  nameEn: string | null;
  categoryId: string;
  categoryName: string | null;
  unit: string | null;
  moq: number;
  spec: string | null;
  hsCode: string | null;
  currency: string;
  basePrice: number;
  floorPrice: number | null;
  costPrice: number | null;
  status: number; // 0上架启用 1下架停用
  remark: string | null;
  priceTiers: PriceTierItem[];
  createTime: string;
}

export interface QuotePriceEvaluation {
  productId: string;
  sku: string;
  currency: string;
  quantity: number;
  moq: number;
  belowMoq: boolean;
  recommendedUnitPrice: number;
  quotedUnitPrice: number;
  belowFloorPrice: boolean;
}

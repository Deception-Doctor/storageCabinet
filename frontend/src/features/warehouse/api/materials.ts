import { http } from '../../../shared/lib/http';

export interface MaterialRow {
  id: number;
  name: string;
  type: string;
  quantity: number;
  unitPrice: number | null;
  totalPrice: number | null;
  lastInTime: string;
  lastInUser: string;
  lastOutTime: string | null;
  lastOutUser: string | null;
  location: string | null;
  supplier: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface StockRecordRow {
  id: number;
  materialId: number;
  materialName: string;
  materialType: string;
  bizType: 'IN' | 'OUT';
  quantity: number;
  unitPrice: number | null;
  totalPrice: number | null;
  operator: string;
  operateTime: string;
  customer: string | null;
  supplier: string | null;
  location: string | null;
  createdAt: string;
}

export interface PageResult<T> {
  records: T[];
  total: number;
  pageNum: number;
  pageSize: number;
}

export interface MaterialQuery {
  keyword?: string;
  type?: string;
  page: number;
  pageSize: number;
}

export interface StockRecordQuery {
  keyword?: string;
  bizType?: string;
  page: number;
  pageSize: number;
}

export interface InboundPayload {
  name: string;
  type: string;
  quantity: number;
  unitPrice: number | null;
  lastInTime: string;
  lastInUser: string;
  location: string | null;
  supplier: string | null;
}

export interface OutboundPayload {
  quantity: number;
  lastOutTime: string;
  lastOutUser: string;
  customer: string | null;
}

async function unwrap<T>(request: Promise<{ data: { data: T } }>): Promise<T> {
  const response = await request;
  return response.data.data;
}

export const getMaterialPage = (params: MaterialQuery) =>
  unwrap<PageResult<MaterialRow>>(http.get<{ data: PageResult<MaterialRow> }>('/materials', { params }));

export const getMaterialTypes = () =>
  unwrap<string[]>(http.get<{ data: string[] }>('/materials/types'));

export const stockIn = (data: InboundPayload) =>
  unwrap<void>(http.post<{ data: void }>('/materials/in', data));

export const stockOut = (id: number, data: OutboundPayload) =>
  unwrap<void>(http.post<{ data: void }>(`/materials/${id}/out`, data));

export const getMaterialRecords = (id: number) =>
  unwrap<StockRecordRow[]>(http.get<{ data: StockRecordRow[] }>(`/materials/${id}/records`));

export const getStockRecordPage = (params: StockRecordQuery) =>
  unwrap<PageResult<StockRecordRow>>(http.get<{ data: PageResult<StockRecordRow> }>('/materials/records', { params }));

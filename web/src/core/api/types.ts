export interface PageResponse<T> {
  total: number;
  list: T[];
}

export interface IdResponse {
  id: string;
}

export interface MutationResponse {
  success: boolean;
}

export interface ErrorBody {
  code: number;
  message: string;
}

export interface PageParams {
  pageNo?: number;
  pageSize?: number;
}

export class ApiError extends Error {
  readonly status: number;
  readonly code: number;

  constructor(status: number, code: number, message: string) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.code = code;
  }
}

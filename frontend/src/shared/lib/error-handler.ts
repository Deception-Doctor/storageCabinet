import { isAxiosError } from 'axios';
import { message } from 'ant-design-vue';
import type { ApiErrorBody } from '../types/http';

export class RequestError extends Error {
  constructor(messageText: string, public readonly code = 'UNKNOWN_ERROR', public readonly status?: number) {
    super(messageText);
    this.name = 'RequestError';
  }
}

const reportedErrors = new WeakSet<object>();
let onSessionExpired: (() => void) | undefined;

export function registerSessionExpiredHandler(handler: () => void) {
  onSessionExpired = handler;
}

export function normalizeError(error: unknown): RequestError {
  if (error instanceof RequestError) return error;
  if (isAxiosError<ApiErrorBody>(error)) {
    if (error.code === 'ECONNABORTED' || error.code === 'ETIMEDOUT') {
      return new RequestError('请求超时，请稍后重试', 'REQUEST_TIMEOUT');
    }
    if (error.code === 'ERR_NETWORK') {
      return new RequestError('网络连接中断，请检查网络后重试', 'ERR_NETWORK');
    }
    const body = error.response?.data;
    const text = body?.error?.message || body?.message;
    return new RequestError(
      typeof text === 'string' && text ? text : '请求失败，请稍后重试',
      body?.error?.code || error.code || 'REQUEST_FAILED',
      error.response?.status,
    );
  }
  return new RequestError(error instanceof Error ? error.message : '操作失败，请稍后重试');
}

export function reportError(error: unknown, options: { expireSession?: boolean } = {}): RequestError {
  const normalized = normalizeError(error);
  const originalIsObject = (typeof error === 'object' && error !== null) || typeof error === 'function';
  if ((originalIsObject && reportedErrors.has(error)) || reportedErrors.has(normalized)) return normalized;
  if (originalIsObject) reportedErrors.add(error);
  reportedErrors.add(normalized);
  if (normalized.status === 401 && options.expireSession !== false) {
    onSessionExpired?.();
    return normalized;
  }
  message.error(normalized.message);
  return normalized;
}

export function reportSuccess(text: string) {
  message.success(text);
}

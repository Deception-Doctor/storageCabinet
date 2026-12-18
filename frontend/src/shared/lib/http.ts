import axios, { type InternalAxiosRequestConfig } from 'axios';
import { normalizeError, reportError, RequestError } from './error-handler';
import {
  clearTokens, isSameSession, needsSessionRenewal, readTokens, saveTokens, type SessionTokens,
} from './auth-session';

/**
 * 用户权限 SDK 的认证与权限管理接口挂在后端的 /ui 下，业务接口挂在 /api 下。
 * SDK 只接受一个 http 适配器，因此按路径前缀分流，避免两套 axios 实例。
 */
const UI_PREFIXES = ['/auth', '/system'];

function resolveBaseURL(url: string | undefined): string {
  return UI_PREFIXES.some((prefix) => url?.startsWith(prefix)) ? '/ui' : '/api';
}

/** 刷新请求不经过业务 401 拦截器，避免递归刷新。 */
export const refreshHttp = axios.create({ baseURL: '/ui', timeout: 20_000, sessionRequired: false });
let refreshInFlight: Promise<string> | undefined;

async function refreshAccess(): Promise<string> {
  if (refreshInFlight) return refreshInFlight;
  const previous = readTokens();
  if (!previous) throw new RequestError('登录状态已失效，请重新登录', 'AUTH_SESSION_EXPIRED', 401);
  const renew = async () => {
    const current = readTokens();
    if (current?.refreshToken !== previous.refreshToken) {
      if (current && isSameSession(previous, current)) return current.accessToken;
      throw new RequestError('登录状态已更新，请重新操作', 'SESSION_CHANGED');
    }
    try {
      const response = await refreshHttp.post<{ data: SessionTokens }>('/auth/refresh', {
        refreshToken: previous.refreshToken,
      });
      if (readTokens()?.refreshToken !== previous.refreshToken) {
        throw new RequestError('登录状态已更新，请重新操作', 'SESSION_CHANGED');
      }
      const next = response.data.data;
      if (!next?.accessToken || !next.refreshToken) throw new RequestError('登录响应无效', 'INVALID_AUTH_RESPONSE', 401);
      saveTokens(next);
      return next.accessToken;
    } catch (error) {
      const latest = readTokens();
      if (latest?.refreshToken !== previous.refreshToken) {
        if (latest && isSameSession(previous, latest)) return latest.accessToken;
        throw new RequestError('登录状态已更新，请重新操作', 'SESSION_CHANGED');
      }
      if (axios.isAxiosError(error) && error.response?.status === 401) {
        clearTokens();
        throw new RequestError('登录状态已失效，请重新登录', 'AUTH_SESSION_EXPIRED', 401);
      }
      throw error;
    }
  };
  // 同源标签页共用浏览器锁，避免一次性刷新令牌被多个页面同时消费。
  const locks = globalThis.navigator?.locks;
  const pending = Promise.resolve(locks
    ? locks.request('warehouse.auth.refresh', { signal: AbortSignal.timeout(20_000) }, renew)
    : renew());
  refreshInFlight = pending;
  try {
    return await pending;
  } catch (error) {
    if (error instanceof DOMException && error.name === 'TimeoutError') {
      throw new RequestError('请求超时，请稍后重试', 'REQUEST_TIMEOUT');
    }
    throw error;
  } finally {
    if (refreshInFlight === pending) refreshInFlight = undefined;
  }
}

export const http = axios.create({ timeout: 20_000, withCredentials: true });

function assertRequestSession(config: InternalAxiosRequestConfig, current: SessionTokens | null) {
  const previous = config.authSession;
  if (previous?.accessToken === current?.accessToken
    || (previous && current && isSameSession(previous, current))) return;
  throw new RequestError('登录状态已更新，请重新操作', 'SESSION_CHANGED');
}

http.interceptors.request.use(async (config) => {
  if (!config.url?.startsWith('/') || config.url.startsWith('//') || config.url.includes('\\')) {
    throw new RequestError('请求地址必须使用后端 API 相对路径', 'INVALID_REQUEST_URL');
  }
  config.baseURL = resolveBaseURL(config.url);
  config.timeout = 20_000;
  config.withCredentials = true;
  if (config.sessionRequired !== false) {
    let tokens = readTokens();
    if (config.authSession === undefined) {
      config.authSession = tokens ? { accessToken: tokens.accessToken } : null;
    }
    assertRequestSession(config, tokens);
    if (tokens && needsSessionRenewal(tokens)) {
      await refreshAccess();
      tokens = readTokens();
      assertRequestSession(config, tokens);
    }
    if (tokens) config.headers.set('Authorization', `Bearer ${tokens.accessToken}`);
    else config.headers.delete('Authorization');
  }
  return config;
});

http.interceptors.response.use(
  (response) => response,
  async (error: unknown) => {
    if (axios.isCancel(error)) return Promise.reject(error);
    if (axios.isAxiosError(error) && error.response?.status === 401
      && error.config && error.config.sessionRequired !== false) {
      const config = error.config;
      try {
        const latest = readTokens();
        assertRequestSession(config, latest);
        if (!config.authRetried && latest) {
          config.authRetried = true;
          if (config.headers.get('Authorization') === `Bearer ${latest.accessToken}`) await refreshAccess();
          // 重试仍经过请求拦截器，在真正发送前再次核对会话。
          return http.request(config);
        }
      } catch (refreshError) {
        if (refreshError instanceof RequestError && refreshError.code === 'SESSION_CHANGED') {
          return Promise.reject(reportError(refreshError, { expireSession: false }));
        }
        return Promise.reject(reportError(refreshError));
      }
    }
    const expireSession = !axios.isAxiosError(error) || error.config?.sessionRequired !== false;
    if (axios.isAxiosError(error) && error.response?.status === 401 && expireSession) clearTokens();
    const normalized = normalizeError(error);
    if (normalized.status !== 401 && axios.isAxiosError(error)
      && error.config?.handledErrorCodes?.includes(normalized.code)) return Promise.reject(normalized);
    return Promise.reject(reportError(error, { expireSession }));
  },
);

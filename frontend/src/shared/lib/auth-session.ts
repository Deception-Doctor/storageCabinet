/** 双 Token 持久化到当前站点，刷新和重开页面时均可恢复。 */
export interface SessionTokens {
  accessToken: string;
  refreshToken: string;
  tokenType: string;
  expiresIn: number;
}

const key = 'warehouse.auth.tokens';
const renewalWindowSeconds = 24 * 60 * 60;
let memory: SessionTokens | null = null;

/** 浏览器禁用存储时保留内存会话，避免存储异常中断登录。 */
function getStorage(name: 'localStorage' | 'sessionStorage'): Storage | undefined {
  try {
    const storage = globalThis[name];
    storage?.getItem(key);
    return storage;
  } catch {
    return undefined;
  }
}

function readStoredTokens(storage: Storage | undefined): SessionTokens | null {
  if (!storage) return null;
  try {
    const value = storage.getItem(key);
    if (!value) return null;
    const parsed: unknown = JSON.parse(value);
    if (typeof parsed === 'object' && parsed !== null
      && 'accessToken' in parsed && typeof parsed.accessToken === 'string'
      && 'refreshToken' in parsed && typeof parsed.refreshToken === 'string') {
      return parsed as SessionTokens;
    }
    storage.removeItem(key);
  } catch {
    try { storage.removeItem(key); } catch { /* 浏览器存储不可用。 */ }
  }
  return null;
}

export function readTokens(): SessionTokens | null {
  const persistent = getStorage('localStorage');
  const legacy = getStorage('sessionStorage');
  const saved = readStoredTokens(persistent);
  if (saved) return saved;
  const previous = readStoredTokens(legacy);
  if (previous) { saveTokens(previous); return previous; }
  return persistent || legacy ? null : memory;
}

export function saveTokens(tokens: SessionTokens) {
  memory = tokens;
  try {
    const persistent = getStorage('localStorage');
    if (persistent) {
      persistent.setItem(key, JSON.stringify(tokens));
      getStorage('sessionStorage')?.removeItem(key);
      return;
    }
  } catch { /* 持久存储不可用时尝试标签页存储。 */ }
  try { getStorage('sessionStorage')?.setItem(key, JSON.stringify(tokens)); } catch { /* 保留内存会话。 */ }
}

export function clearTokens() {
  memory = null;
  for (const name of ['localStorage', 'sessionStorage'] as const) {
    try { getStorage(name)?.removeItem(key); } catch { /* 存储不可用不影响退出。 */ }
  }
}

/** 这里只读取调度所需的声明；令牌真伪和有效期由 Java 校验。 */
function readClaims(token: string): { exp?: number; sid?: string; sub?: string } | undefined {
  try {
    const payload = token.split('.')[1];
    if (!payload) return undefined;
    return JSON.parse(atob(payload.replace(/-/g, '+').replace(/_/g, '/')));
  } catch {
    return undefined;
  }
}

export function needsSessionRenewal(tokens: SessionTokens): boolean {
  const expiry = readClaims(tokens.accessToken)?.exp;
  return typeof expiry === 'number' && Number.isFinite(expiry)
    && expiry - Date.now() / 1_000 <= renewalWindowSeconds;
}

/** 同一会话在其他标签页续签时可以复用结果，切换账号则停止旧请求。 */
export function isSameSession(
  previous: Pick<SessionTokens, 'accessToken'>, next: Pick<SessionTokens, 'accessToken'>,
): boolean {
  const first = readClaims(previous.accessToken);
  const second = readClaims(next.accessToken);
  return !!first?.sid && !!first.sub && first.sid === second?.sid && first.sub === second?.sub;
}

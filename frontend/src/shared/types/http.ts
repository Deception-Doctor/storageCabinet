import 'axios';

export interface ApiErrorBody {
  message?: string;
  error?: { code?: string; message?: string };
}

declare module 'axios' {
  interface AxiosRequestConfig {
    /** 每个业务请求最多重试一次。 */
    authRetried?: boolean;
    /** 首次请求的会话快照；只允许同一用户、同一登录会话内的令牌轮换。 */
    authSession?: { accessToken: string } | null;
    /** 登录等公开接口的 401 表示请求失败，而非已有会话过期。 */
    sessionRequired?: boolean;
    /** 由调用方恢复并在恢复失败时上报的业务错误；401 始终由会话处理接管。 */
    handledErrorCodes?: string[];
  }
}

/**
 * 请求拦截器已统一提示错误，页面只需要知道这次调用是否成功。
 * 返回 true 表示完成，false 表示已被拦截器提示过。
 */
export async function attempt(action: Promise<unknown>): Promise<boolean> {
  try {
    await action;
    return true;
  } catch {
    return false;
  }
}

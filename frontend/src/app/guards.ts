import { router } from '../router';
import { pinia } from './pinia';
import { useAuthStore } from '../features/auth/stores/auth';
import { registerSessionExpiredHandler, reportError } from '../shared/lib/error-handler';

/** 登录恢复、密码有效期和菜单权限守卫，规则与 helix-console 保持一致。 */
export function installGuards() {
  let loginRedirectPending = false;
  router.beforeEach(async (to) => {
    const auth = useAuthStore(pinia);
    const login = { name: 'login', query: { redirect: to.fullPath } };
    try {
      await auth.restore();
    } catch {
      if (auth.isAuthenticated) return false;
    }
    if (to.name === 'login') return auth.isAuthenticated ? auth.firstPage : true;
    if (!auth.isAuthenticated) return login;
    if (auth.passwordChangeRequired) return to.name === 'change-password' ? true : { name: 'change-password' };
    if (to.name === 'change-password') return auth.firstPage;
    const group = to.meta.menuGroup as string | undefined;
    if (group && !auth.can(group)) return auth.firstPage;
    return true;
  });
  registerSessionExpiredHandler(() => {
    useAuthStore(pinia).clearSession();
    if (router.currentRoute.value.name !== 'login' && !loginRedirectPending) {
      loginRedirectPending = true;
      void router.replace({ name: 'login' }).catch(reportError).finally(() => {
        loginRedirectPending = false;
      });
    }
  });
}

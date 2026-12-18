import { configureUserAccess, useAuthStore } from '@helix/user-access';
import { getFirstPage } from '../../../app/navigation';
import { clearTokens, readTokens, saveTokens } from '../../../shared/lib/auth-session';
import { reportError } from '../../../shared/lib/error-handler';
import { http } from '../../../shared/lib/http';

configureUserAccess({ http, readTokens, saveTokens, clearTokens, getFirstPage, reportError });

export { useAuthStore };

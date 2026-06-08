// Token storage + login state. Stored in sessionStorage so tab-scoped.

const TOKEN_KEY = 'jira_token';
const USER_KEY  = 'jira_user';
const EXP_KEY   = 'jira_exp';

export interface SessionInfo {
  token: string;
  username: string;
  expiresAt: number;          // ms epoch
}

export function getSession(): SessionInfo | null {
  const token = sessionStorage.getItem(TOKEN_KEY);
  const user  = sessionStorage.getItem(USER_KEY);
  const exp   = sessionStorage.getItem(EXP_KEY);
  if (!token || !user || !exp) return null;
  const expiresAt = parseInt(exp, 10);
  if (Date.now() > expiresAt) {
    clearSession();
    return null;
  }
  return { token, username: user, expiresAt };
}

export function setSession(s: SessionInfo): void {
  sessionStorage.setItem(TOKEN_KEY, s.token);
  sessionStorage.setItem(USER_KEY, s.username);
  sessionStorage.setItem(EXP_KEY, String(s.expiresAt));
}

export function clearSession(): void {
  sessionStorage.removeItem(TOKEN_KEY);
  sessionStorage.removeItem(USER_KEY);
  sessionStorage.removeItem(EXP_KEY);
}

export function isAuthenticated(): boolean {
  return getSession() !== null;
}

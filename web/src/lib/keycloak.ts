/**
 * Keycloak token client for the in-app login form.
 *
 * The demo uses Keycloak Direct Access Grant (password grant) so the user never
 * leaves the NexusAI UI. For a production deployment prefer Authorization Code
 * + PKCE with an HttpOnly BFF session instead of storing tokens in localStorage.
 */

const keycloakUrl = (
  import.meta.env.VITE_KEYCLOAK_URL || `${window.location.origin}/keycloak`
).replace(/\/$/, '');
const realm = import.meta.env.VITE_KEYCLOAK_REALM || 'nexus';
const clientId = import.meta.env.VITE_KEYCLOAK_CLIENT_ID || 'nexus-web';

const tokenUrl = `${keycloakUrl}/realms/${realm}/protocol/openid-connect/token`;
const logoutUrl = `${keycloakUrl}/realms/${realm}/protocol/openid-connect/logout`;
const STORAGE_KEY = 'nexus.auth.session';
export const AUTH_EXPIRED_EVENT = 'nexus:auth-expired';

interface Session {
  accessToken: string;
  refreshToken: string;
  expiresAt: number;
  refreshExpiresAt: number;
}

interface TokenResponse {
  access_token: string;
  refresh_token?: string;
  expires_in?: number;
  refresh_expires_in?: number;
}

export class AuthError extends Error {
  status: number;
  code?: string;

  constructor(message: string, status: number, code?: string) {
    super(message);
    this.name = 'AuthError';
    this.status = status;
    this.code = code;
  }
}

let memorySession: Session | null = null;
let refreshPromise: Promise<string> | null = null;

function loadSession(): Session | null {
  if (memorySession) return memorySession;
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (!raw) return null;
    const parsed = JSON.parse(raw) as Session;
    if (!parsed.accessToken || !parsed.refreshToken) return null;
    memorySession = parsed;
    return parsed;
  } catch {
    return null;
  }
}

function saveSession(data: TokenResponse, previousRefresh?: string): Session {
  const now = Date.now();
  const session: Session = {
    accessToken: data.access_token,
    refreshToken: data.refresh_token || previousRefresh || '',
    expiresAt: now + (data.expires_in ?? 300) * 1000,
    refreshExpiresAt: now + (data.refresh_expires_in ?? 1800) * 1000
  };
  memorySession = session;
  localStorage.setItem(STORAGE_KEY, JSON.stringify(session));
  return session;
}

export function clearSession(): void {
  const hadSession = Boolean(memorySession || localStorage.getItem(STORAGE_KEY));
  memorySession = null;
  localStorage.removeItem(STORAGE_KEY);
  if (hadSession) {
    window.dispatchEvent(new Event(AUTH_EXPIRED_EVENT));
  }
}

function decodeToken(token: string): Record<string, unknown> {
  try {
    const payload = token.split('.')[1];
    const normalized = payload.replace(/-/g, '+').replace(/_/g, '/');
    const padded = normalized.padEnd(Math.ceil(normalized.length / 4) * 4, '=');
    const bytes = Uint8Array.from(atob(padded), (char) => char.charCodeAt(0));
    return JSON.parse(new TextDecoder().decode(bytes)) as Record<string, unknown>;
  } catch {
    return {};
  }
}

export function tokenClaims(): Record<string, unknown> | undefined {
  const session = loadSession();
  return session ? decodeToken(session.accessToken) : undefined;
}

export function tokenRoles(): string[] {
  const parsed = tokenClaims();
  const realmAccess = parsed?.realm_access as { roles?: string[] } | undefined;
  return (realmAccess?.roles ?? []).map((role) => role.toUpperCase());
}

export function isAdmin(): boolean {
  return tokenRoles().includes('ADMIN');
}

export function displayName(): string {
  const parsed = tokenClaims();
  return String(parsed?.name ?? parsed?.preferred_username ?? 'Nexus user');
}

export function email(): string {
  const parsed = tokenClaims();
  return String(parsed?.email ?? '');
}

async function requestToken(params: Record<string, string>): Promise<TokenResponse> {
  const response = await fetch(tokenUrl, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/x-www-form-urlencoded',
      Accept: 'application/json'
    },
    body: new URLSearchParams({ client_id: clientId, ...params })
  });

  if (!response.ok) {
    const body = await response.json().catch(() => ({}));
    const code = String(body?.error ?? 'login_failed');
    const message =
      code === 'invalid_grant'
        ? 'Неверный логин или пароль'
        : code === 'unauthorized_client'
          ? 'Вход по паролю отключён в Keycloak'
          : code === 'invalid_client'
            ? 'Клиент Keycloak настроен неверно'
            : String(body?.error_description ?? 'Не удалось войти');
    throw new AuthError(message, response.status, code);
  }

  return (await response.json()) as TokenResponse;
}

export async function login(username: string, password: string): Promise<void> {
  const data = await requestToken({
    grant_type: 'password',
    username,
    password,
    scope: 'openid profile email'
  });
  saveSession(data);
}

async function refreshSession(session: Session): Promise<string> {
  if (refreshPromise) return refreshPromise;
  refreshPromise = (async () => {
    const data = await requestToken({
      grant_type: 'refresh_token',
      refresh_token: session.refreshToken
    });
    return saveSession(data, session.refreshToken).accessToken;
  })().finally(() => {
    refreshPromise = null;
  });
  return refreshPromise;
}

export async function getToken(): Promise<string> {
  const session = loadSession();
  if (!session) {
    throw new AuthError('Требуется вход', 401, 'not_authenticated');
  }
  if (Date.now() < session.expiresAt - 30_000) {
    return session.accessToken;
  }
  try {
    return await refreshSession(session);
  } catch (error) {
    clearSession();
    throw error;
  }
}

export async function initAuth(): Promise<boolean> {
  const session = loadSession();
  if (!session) return false;
  if (Date.now() >= session.refreshExpiresAt) {
    clearSession();
    return false;
  }
  try {
    await getToken();
    return true;
  } catch {
    clearSession();
    return false;
  }
}

export async function logout(): Promise<void> {
  const session = loadSession();
  clearSession();
  if (!session?.refreshToken) return;
  try {
    await fetch(logoutUrl, {
      method: 'POST',
      headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
      body: new URLSearchParams({
        client_id: clientId,
        refresh_token: session.refreshToken
      })
    });
  } catch {
    // Local logout is enough; Keycloak session is best-effort.
  }
}

import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from 'react';
import type { ReactNode } from 'react';
import { api } from './lib/api';
import {
  AUTH_EXPIRED_EVENT,
  displayName as tokenDisplayName,
  email as tokenEmail,
  initAuth,
  isAdmin as tokenIsAdmin,
  login as authLogin,
  logout as authLogout,
  tokenClaims,
  tokenRoles
} from './lib/keycloak';
import type { Profile } from './lib/types';

interface AuthContextValue {
  ready: boolean;
  authenticated: boolean;
  profile: Profile | null;
  isAdmin: boolean;
  login: (username: string, password: string) => Promise<void>;
  logout: () => Promise<void>;
  refreshProfile: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | null>(null);

function fallbackProfile(): Profile {
  const parsed = tokenClaims();
  return {
    id: String(parsed?.sub ?? parsed?.preferred_username ?? ''),
    email: tokenEmail(),
    displayName: tokenDisplayName(),
    locale: 'ru',
    timezone: 'Europe/Moscow',
    roles: tokenRoles(),
    active: true,
    createdAt: new Date().toISOString()
  };
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const [ready, setReady] = useState(false);
  const [authenticated, setAuthenticated] = useState(false);
  const [profile, setProfile] = useState<Profile | null>(null);
  const started = useRef(false);

  useEffect(() => {
    if (started.current) return;
    started.current = true;

    initAuth()
      .then(async (isAuthenticated) => {
        setAuthenticated(isAuthenticated);
        if (isAuthenticated) {
          try {
            setProfile(await api.getProfile());
          } catch {
            setProfile(fallbackProfile());
          }
        }
      })
      .catch(() => setAuthenticated(false))
      .finally(() => setReady(true));
  }, []);

  useEffect(() => {
    const onExpired = () => {
      setAuthenticated(false);
      setProfile(null);
    };
    window.addEventListener(AUTH_EXPIRED_EVENT, onExpired);
    return () => window.removeEventListener(AUTH_EXPIRED_EVENT, onExpired);
  }, []);

  const refreshProfile = useCallback(async () => {
    if (!authenticated) return;
    try {
      setProfile(await api.getProfile());
    } catch {
      // Keep the last known profile; pages surface their own errors.
    }
  }, [authenticated]);

  const login = useCallback(async (username: string, password: string) => {
    await authLogin(username, password);
    setAuthenticated(true);
    try {
      setProfile(await api.getProfile());
    } catch {
      setProfile(fallbackProfile());
    }
  }, []);

  const logout = useCallback(async () => {
    await authLogout();
    setAuthenticated(false);
    setProfile(null);
  }, []);

  const value = useMemo<AuthContextValue>(
    () => ({
      ready,
      authenticated,
      profile,
      isAdmin: Boolean(profile?.roles?.map((role) => role.toUpperCase()).includes('ADMIN')) || tokenIsAdmin(),
      login,
      logout,
      refreshProfile
    }),
    [ready, authenticated, profile, login, logout, refreshProfile]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const context = useContext(AuthContext);
  if (!context) throw new Error('useAuth must be used inside AuthProvider');
  return context;
}

import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import api, { isJwtExpired } from '../api/axios';

const TOKEN_KEY = 'erp_admin_token';
const USER_KEY = 'erp_admin_user';

const AuthContext = createContext(null);

const readStoredUser = () => {
  try {
    return JSON.parse(localStorage.getItem(USER_KEY));
  } catch {
    return null;
  }
};

export function AuthProvider({ children }) {
  const [token, setToken] = useState(() => localStorage.getItem(TOKEN_KEY));
  const [user, setUser] = useState(readStoredUser);
  const [loading, setLoading] = useState(false);

  const logout = useCallback(() => {
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(USER_KEY);
    setToken(null);
    setUser(null);
  }, []);

  useEffect(() => {
    if (token && isJwtExpired(token)) {
      logout();
    }
  }, [logout, token]);

  useEffect(() => {
    window.addEventListener('auth:logout', logout);
    return () => window.removeEventListener('auth:logout', logout);
  }, [logout]);

  const login = useCallback(async ({ email, password }) => {
    setLoading(true);
    try {
      const { data } = await api.post('/auth/login', { email, password });
      const accessToken = data.accessToken || data.token;
      if (!accessToken) {
        throw new Error('Login response did not include an access token');
      }

      localStorage.setItem(TOKEN_KEY, accessToken);
      setToken(accessToken);

      const profile = {
        email,
        name: data.name || email.split('@')[0],
        role: data.role || 'ADMIN',
      };

      try {
        const me = await api.get('/auth/me', {
          headers: { Authorization: `Bearer ${accessToken}` },
        });
        Object.assign(profile, me.data);
      } catch {
        // The login flow remains usable if the profile endpoint is unavailable.
      }

      localStorage.setItem(USER_KEY, JSON.stringify(profile));
      setUser(profile);
      return profile;
    } finally {
      setLoading(false);
    }
  }, []);

  const value = useMemo(
    () => ({
      token,
      user,
      loading,
      login,
      logout,
      isAuthenticated: Boolean(token) && !isJwtExpired(token),
    }),
    [loading, login, logout, token, user],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error('useAuth must be used inside AuthProvider');
  }
  return context;
}

import React, { createContext, useCallback, useContext, useEffect, useState } from 'react';
import api, { getStoredToken, setStoredToken, setUnauthorizedHandler } from '../services/api';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [businessProfile, setBusinessProfile] = useState(null);
  const [token, setToken] = useState(() => getStoredToken());
  const [loading, setLoading] = useState(() => Boolean(getStoredToken()));

  const logout = useCallback(() => {
    setStoredToken(null);
    setToken(null);
    setUser(null);
    setBusinessProfile(null);
  }, []);

  useEffect(() => {
    setUnauthorizedHandler(() => {
      logout();
    });
  }, [logout]);

  const refreshUser = useCallback(async () => {
    const currentToken = getStoredToken();
    if (!currentToken) {
      setLoading(false);
      return null;
    }
    try {
      const { data } = await api.get('/auth/me');
      setUser(data.user);
      setBusinessProfile(data.businessProfile);
      return data;
    } catch {
      logout();
      return null;
    } finally {
      setLoading(false);
    }
  }, [logout]);

  useEffect(() => {
    refreshUser();
  }, [refreshUser]);

  const applyAuthResponse = (data) => {
    setStoredToken(data.token);
    setToken(data.token);
    setUser(data.user);
    setBusinessProfile(data.businessProfile);
    return data;
  };

  const login = async (email, password, options = {}) => {
    const { data } = await api.post('/auth/login', { email, password });
    const requiredRole = options?.requiredRole;
    if (requiredRole && data.user?.role !== requiredRole) {
      const portalMessage =
        requiredRole === 'VERIFIER'
          ? 'This login is for Reviewer (Verifier) accounts only. Use Organization Sign In for supplier/buyer accounts.'
          : 'Reviewer accounts must sign in using the dedicated Reviewer Login page.';
      const roleError = new Error(portalMessage);
      roleError.code = 'WRONG_PORTAL_ROLE';
      roleError.actualRole = data.user?.role;
      throw roleError;
    }
    return applyAuthResponse(data);
  };

  const register = async (payload) => {
    const { data } = await api.post('/auth/register', payload);
    return applyAuthResponse(data);
  };

  const updateProfile = async (payload) => {
    const { data } = await api.put('/auth/profile', payload);
    setUser(data.user);
    setBusinessProfile(data.businessProfile);
    return data;
  };

  const updateCredentials = async (payload) => {
    const { data } = await api.put('/auth/credentials', payload);
    return applyAuthResponse(data);
  };

  const value = {
    user,
    businessProfile,
    token,
    loading,
    isAuthenticated: Boolean(user && token),
    login,
    register,
    updateProfile,
    updateCredentials,
    logout,
    refreshUser,
  };

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth must be used inside AuthProvider');
  }
  return ctx;
}

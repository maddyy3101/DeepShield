import { create } from 'zustand';
import type { UserResponse, TokenResponse } from '../types/api';
import { authApi } from '../api/client';

export type UserType = 'individual' | 'organization' | 'admin';

interface AuthState {
  user: UserResponse | null;
  accessToken: string | null;
  refreshToken: string | null;
  isAuthenticated: boolean;
  userType: UserType | null;
  setAuth: (user: UserResponse, tokens: TokenResponse, userType: UserType) => void;
  updateTokens: (tokens: TokenResponse) => void;
  logout: () => void;
}

const signedOut = {
  user: null,
  accessToken: null,
  refreshToken: null,
  isAuthenticated: false,
  userType: null,
};

function readSession() {
  try {
    const accessToken = sessionStorage.getItem('accessToken');
    const savedUser = sessionStorage.getItem('user');
    if (!accessToken || !savedUser) return signedOut;

    const user = JSON.parse(savedUser) as UserResponse | null;
    if (!user) return signedOut;

    return {
      user,
      accessToken,
      refreshToken: sessionStorage.getItem('refreshToken'),
      isAuthenticated: true,
      userType: sessionStorage.getItem('userType') as UserType | null,
    };
  } catch {
    return signedOut;
  }
}

export const useAuthStore = create<AuthState>((set) => ({
  ...readSession(),

  setAuth: (user, tokens, userType) => {
    sessionStorage.setItem('accessToken', tokens.accessToken);
    sessionStorage.setItem('refreshToken', tokens.refreshToken);
    sessionStorage.setItem('user', JSON.stringify(user));
    sessionStorage.setItem('userType', userType);
    set({ user, accessToken: tokens.accessToken, refreshToken: tokens.refreshToken, isAuthenticated: true, userType });
  },

  updateTokens: ({ accessToken, refreshToken }) => {
    sessionStorage.setItem('accessToken', accessToken);
    sessionStorage.setItem('refreshToken', refreshToken);
    set({ accessToken, refreshToken });
  },

  logout: () => {
    const refreshToken = sessionStorage.getItem('refreshToken');
    sessionStorage.clear();
    set(signedOut);
    if (refreshToken) void authApi.logout(refreshToken).catch(() => {});
  },
}));

import { create } from 'zustand';
import type { UserResponse, TokenResponse } from '../types/api';

export type UserType = 'individual' | 'organization' | 'admin';

interface AuthState {
  user: UserResponse | null;
  accessToken: string | null;
  refreshToken: string | null;
  isAuthenticated: boolean;
  userType: UserType | null;
  setAuth: (user: UserResponse, tokens: TokenResponse, userType: UserType) => void;
  logout: () => void;
  hydrate: () => void;
}

export const useAuthStore = create<AuthState>((set) => ({
  user: null,
  accessToken: null,
  refreshToken: null,
  isAuthenticated: false,
  userType: null,

  setAuth: (user, tokens, userType) => {
    sessionStorage.setItem('accessToken', tokens.accessToken);
    sessionStorage.setItem('refreshToken', tokens.refreshToken);
    sessionStorage.setItem('user', JSON.stringify(user));
    sessionStorage.setItem('userType', userType);
    set({ user, accessToken: tokens.accessToken, refreshToken: tokens.refreshToken, isAuthenticated: true, userType });
  },

  logout: () => {
    sessionStorage.clear();
    set({ user: null, accessToken: null, refreshToken: null, isAuthenticated: false, userType: null });
  },

  hydrate: () => {
    const token = sessionStorage.getItem('accessToken');
    const userStr = sessionStorage.getItem('user');
    const userType = sessionStorage.getItem('userType') as UserType | null;
    if (token && userStr) {
      try {
        const user = JSON.parse(userStr) as UserResponse;
        set({ user, accessToken: token, refreshToken: sessionStorage.getItem('refreshToken'), isAuthenticated: true, userType });
      } catch {
        sessionStorage.clear();
      }
    }
  },
}));

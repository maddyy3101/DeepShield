import axios from 'axios';
import type {
  RegisterRequest,
  LoginRequest,
  TokenResponse,
  UserResponse,
  VideoResponse,
  AnalysisResponse,
  DashboardResponse,
  AuditLogEntry,
} from '../types/api';
import { mockAuth, mockVideos, mockAdmin } from './mockAdapter';

const USE_MOCK = import.meta.env.VITE_USE_MOCK_API !== 'false';

const axiosInstance = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080',
});

axiosInstance.interceptors.request.use((config) => {
  const token = sessionStorage.getItem('accessToken');
  if (token) config.headers.Authorization = `Bearer ${token}`;
  return config;
});

let isRefreshing = false;
let failedQueue: Array<{ resolve: (v: unknown) => void; reject: (e: unknown) => void }> = [];

const processQueue = (error: unknown, token: string | null) => {
  failedQueue.forEach((p) => (error ? p.reject(error) : p.resolve(token)));
  failedQueue = [];
};

axiosInstance.interceptors.response.use(
  (res) => res,
  async (error) => {
    const original = error.config;
    if (error.response?.status === 401 && !original._retry) {
      if (isRefreshing) {
        return new Promise((resolve, reject) => failedQueue.push({ resolve, reject }))
          .then((token) => { original.headers.Authorization = `Bearer ${token}`; return axiosInstance(original); })
          .catch((e) => Promise.reject(e));
      }
      original._retry = true;
      isRefreshing = true;
      const refreshToken = sessionStorage.getItem('refreshToken');
      if (!refreshToken) { processQueue(error, null); isRefreshing = false; return Promise.reject(error); }
      try {
        const { data } = await axiosInstance.post<TokenResponse>('/api/auth/refresh', { refreshToken });
        sessionStorage.setItem('accessToken', data.accessToken);
        processQueue(null, data.accessToken);
        original.headers.Authorization = `Bearer ${data.accessToken}`;
        return axiosInstance(original);
      } catch (e) {
        processQueue(e, null);
        sessionStorage.clear();
        window.location.href = '/login';
        return Promise.reject(e);
      } finally {
        isRefreshing = false;
      }
    }
    return Promise.reject(error);
  }
);

export const authApi = {
  async login(req: LoginRequest): Promise<{ token: TokenResponse; user: UserResponse }> {
    if (USE_MOCK) return mockAuth.login(req);
    const { data } = await axiosInstance.post('/api/auth/login', req);
    return data;
  },
  async register(req: RegisterRequest): Promise<{ token: TokenResponse; user: UserResponse }> {
    if (USE_MOCK) return mockAuth.register(req);
    const { data } = await axiosInstance.post('/api/auth/register', req);
    return data;
  },
  async refreshToken(refreshToken: string): Promise<TokenResponse> {
    if (USE_MOCK) return mockAuth.refreshToken(refreshToken);
    const { data } = await axiosInstance.post('/api/auth/refresh', { refreshToken });
    return data;
  },
  async requestPasswordReset(email: string): Promise<void> {
    if (USE_MOCK) return mockAuth.requestPasswordReset(email);
    await axiosInstance.post('/api/auth/forgot-password', { email });
  },
  async resetPassword(token: string, newPassword: string): Promise<void> {
    if (USE_MOCK) return mockAuth.resetPassword(token, newPassword);
    await axiosInstance.post('/api/auth/reset-password', { token, newPassword });
  },
};

export const videosApi = {
  async list(): Promise<VideoResponse[]> {
    if (USE_MOCK) return mockVideos.list();
    const { data } = await axiosInstance.get('/api/videos');
    return data;
  },
  async upload(file: File, onProgress: (pct: number) => void): Promise<VideoResponse> {
    if (USE_MOCK) return mockVideos.upload(file, onProgress);
    const form = new FormData();
    form.append('file', file);
    const { data } = await axiosInstance.post('/api/videos/upload', form, {
      onUploadProgress: (e) => onProgress(Math.round((e.loaded * 100) / (e.total ?? 1))),
    });
    return data;
  },
  async analyze(videoId: string): Promise<AnalysisResponse> {
    if (USE_MOCK) return mockVideos.analyze(videoId);
    const { data } = await axiosInstance.post(`/api/videos/${videoId}/analyze`);
    return data;
  },
  async getAnalysis(videoId: string): Promise<AnalysisResponse | null> {
    if (USE_MOCK) return mockVideos.getAnalysis(videoId);
    const { data } = await axiosInstance.get(`/api/videos/${videoId}/analysis`);
    return data;
  },
  async getById(videoId: string): Promise<VideoResponse | null> {
    if (USE_MOCK) return mockVideos.getById(videoId);
    const { data } = await axiosInstance.get(`/api/videos/${videoId}`);
    return data;
  },
};

export const adminApi = {
  async getDashboard(): Promise<DashboardResponse> {
    if (USE_MOCK) return mockAdmin.getDashboard();
    const { data } = await axiosInstance.get('/api/admin/dashboard');
    return data;
  },
  async getUsers(): Promise<UserResponse[]> {
    if (USE_MOCK) return mockAdmin.getUsers();
    const { data } = await axiosInstance.get('/api/admin/users');
    return data;
  },
  async getAllVideos(): Promise<VideoResponse[]> {
    if (USE_MOCK) return mockAdmin.getAllVideos();
    const { data } = await axiosInstance.get('/api/admin/videos');
    return data;
  },
  async getAuditLog(): Promise<AuditLogEntry[]> {
    if (USE_MOCK) return mockAdmin.getAuditLog();
    const { data } = await axiosInstance.get('/api/admin/audit-log');
    return data;
  },
};

export const reportsApi = {
  async downloadPdf(analysisId: string): Promise<Blob> {
    if (USE_MOCK) {
      return new Blob([`Mock PDF report content for analysis ${analysisId}`], { type: 'application/pdf' });
    }
    const { data } = await axiosInstance.get(`/api/reports/${analysisId}/pdf`, { responseType: 'blob' });
    return data;
  },
};


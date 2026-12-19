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
import { useAuthStore } from '../store/authStore';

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
    const isAuthRequest = original?.url?.startsWith('/api/auth/');
    const isReportDownload = original?.url?.startsWith('/api/reports/');
    if (error.response?.status === 401 && original && !original._retry && !isAuthRequest) {
      if (isRefreshing) {
        return new Promise((resolve, reject) => failedQueue.push({ resolve, reject }))
          .then((token) => { original.headers.Authorization = `Bearer ${token}`; return axiosInstance(original); })
          .catch((e) => Promise.reject(e));
      }
      original._retry = true;
      isRefreshing = true;
      const refreshToken = sessionStorage.getItem('refreshToken');
      if (!refreshToken) {
        processQueue(error, null);
        isRefreshing = false;
        if (!isReportDownload) {
          useAuthStore.getState().logout();
          window.location.assign('/login');
        }
        return Promise.reject(error);
      }
      try {
        const { data } = await axiosInstance.post<TokenResponse>('/api/auth/refresh', { refreshToken });
        sessionStorage.setItem('accessToken', data.accessToken);
        processQueue(null, data.accessToken);
        original.headers.Authorization = `Bearer ${data.accessToken}`;
        return axiosInstance(original);
      } catch (e) {
        processQueue(e, null);
        if (!isReportDownload) {
          useAuthStore.getState().logout();
          window.location.assign('/login');
        }
        return Promise.reject(isReportDownload ? error : e);
      } finally {
        isRefreshing = false;
      }
    }
    return Promise.reject(error);
  }
);

export const authApi = {
  async login(req: LoginRequest): Promise<{ token: TokenResponse; user: UserResponse }> {
    const { data } = await axiosInstance.post('/api/auth/login', req);
    return data;
  },
  async register(req: RegisterRequest): Promise<{ token: TokenResponse; user: UserResponse }> {
    const { data } = await axiosInstance.post('/api/auth/register', req);
    return data;
  },
  async refreshToken(refreshToken: string): Promise<TokenResponse> {
    const { data } = await axiosInstance.post('/api/auth/refresh', { refreshToken });
    return data;
  },
  async requestPasswordReset(email: string): Promise<void> {
    await axiosInstance.post('/api/auth/forgot-password', { email });
  },
  async resetPassword(token: string, newPassword: string): Promise<void> {
    await axiosInstance.post('/api/auth/reset-password', { token, newPassword });
  },
};

export const videosApi = {
  async list(): Promise<VideoResponse[]> {
    const { data } = await axiosInstance.get('/api/videos');
    return data;
  },
  async upload(file: File, onProgress: (pct: number) => void): Promise<VideoResponse> {
    const form = new FormData();
    form.append('file', file);
    const { data } = await axiosInstance.post('/api/videos/upload', form, {
      onUploadProgress: (e) => onProgress(Math.round((e.loaded * 100) / (e.total ?? 1))),
    });
    return data;
  },
  async analyze(videoId: string, requestId: string): Promise<AnalysisResponse> {
    const { data } = await axiosInstance.post(`/api/videos/${videoId}/analyze`, undefined, { headers: { 'X-Inference-Request-Id': requestId } });
    return data;
  },
  async getInferenceProgress(requestId: string): Promise<{ percent: number; stage: string }> {
    const base = import.meta.env.VITE_INFERENCE_URL ?? 'http://localhost:8000';
    return (await axios.get(`${base}/api/progress/${requestId}`)).data;
  },
  async getAnalysis(videoId: string): Promise<AnalysisResponse | null> {
    try {
      const { data } = await axiosInstance.get(`/api/videos/${videoId}/analysis`);
      return data;
    } catch (error) {
      if (axios.isAxiosError(error) && error.response?.status === 404
          && error.response.data?.message === 'No analysis found for this video') return null;
      throw error;
    }
  },
  async calculatePhotoMetrics(videoId: string, signal?: AbortSignal): Promise<AnalysisResponse['artifacts']> {
    const { data } = await axiosInstance.post(`/api/videos/${videoId}/analysis/photo-metrics`, undefined, { signal });
    return data;
  },
  async getById(videoId: string): Promise<VideoResponse | null> {
    const { data } = await axiosInstance.get(`/api/videos/${videoId}`);
    return data;
  },
};

export const adminApi = {
  async getDashboard(): Promise<DashboardResponse> {
    const { data } = await axiosInstance.get('/api/admin/dashboard');
    return data;
  },
  async getUsers(): Promise<UserResponse[]> {
    const { data } = await axiosInstance.get('/api/admin/users');
    return data;
  },
  async getAllVideos(): Promise<VideoResponse[]> {
    const { data } = await axiosInstance.get('/api/admin/videos');
    return data;
  },
  async getAuditLog(): Promise<AuditLogEntry[]> {
    const { data } = await axiosInstance.get('/api/admin/audit-log');
    return data;
  },
};

export const reportsApi = {
  async downloadPdf(analysisId: string): Promise<{ blob: Blob; disposition?: string }> {
    try {
      const { data, headers } = await axiosInstance.get<Blob>(`/api/reports/${analysisId}/pdf`, {
        responseType: 'blob',
      });
      return { blob: data, disposition: headers['content-disposition'] };
    } catch (error) {
      if (axios.isAxiosError(error) && error.response?.data instanceof Blob) {
        const response = error.response;
        try {
          response.data = JSON.parse(await response.data.text());
        } catch {
          // The response may be empty or come from a proxy.
        }
      }
      throw error;
    }
  },
};

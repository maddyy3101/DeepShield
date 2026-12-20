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

let pendingRefresh: { token: string; result: Promise<TokenResponse> } | undefined;

function refreshSession(refreshToken: string): Promise<TokenResponse> {
  if (pendingRefresh?.token === refreshToken) return pendingRefresh.result;

  const result = authApi.refreshToken(refreshToken).then((tokens) => {
    if (sessionStorage.getItem('refreshToken') !== refreshToken) {
      void authApi.logout(tokens.refreshToken).catch(() => {});
      throw new Error('The session changed during refresh');
    }
    useAuthStore.getState().updateTokens(tokens);
    return tokens;
  }).finally(() => {
    if (pendingRefresh?.result === result) pendingRefresh = undefined;
  });
  pendingRefresh = { token: refreshToken, result };
  return result;
}

function endExpiredSession() {
  useAuthStore.getState().logout();
  window.location.assign('/get-started');
}

axiosInstance.interceptors.response.use(
  (res) => res,
  async (error) => {
    const original = error.config;
    const isAuthRequest = original?.url?.startsWith('/api/auth/');
    const isReportDownload = original?.url?.startsWith('/api/reports/');
    if (error.response?.status === 401 && original && !original._retry && !isAuthRequest) {
      original._retry = true;
      const accessToken = sessionStorage.getItem('accessToken');
      if (accessToken && original.headers.Authorization !== `Bearer ${accessToken}`) {
        return axiosInstance(original);
      }
      const refreshToken = sessionStorage.getItem('refreshToken');
      if (!refreshToken) {
        if (!isReportDownload && accessToken) {
          endExpiredSession();
        }
        return Promise.reject(error);
      }
      try {
        await refreshSession(refreshToken);
        return axiosInstance(original);
      } catch (e) {
        if (!isReportDownload && sessionStorage.getItem('refreshToken') === refreshToken) {
          endExpiredSession();
        }
        return Promise.reject(isReportDownload ? error : e);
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
  async logout(refreshToken: string): Promise<void> {
    await axiosInstance.post('/api/auth/logout', { refreshToken });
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
  async getInferenceProgress(videoId: string, requestId: string): Promise<{ percent: number; stage: string }> {
    const { data } = await axiosInstance.get(`/api/videos/${videoId}/progress`, { params: { requestId } });
    return data;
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
  async loadHeatmap(analysisId: string, index: number, original: boolean, signal: AbortSignal): Promise<Blob> {
    const { data } = await axiosInstance.get<Blob>(`/api/analysis/${analysisId}/heatmaps/${index}`, {
      params: { original }, responseType: 'blob', signal,
    });
    return data;
  },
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

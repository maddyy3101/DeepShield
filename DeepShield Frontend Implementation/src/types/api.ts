export interface RegisterRequest {
  name: string;
  email: string;
  password: string;
  designation?: string;
  organization?: string;
  role?: 'ADMIN' | 'INVESTIGATOR' | 'ANALYST';
}

export interface LoginRequest {
  email: string;
  password: string;
}

export interface TokenResponse {
  accessToken: string;
  refreshToken: string;
  tokenType: string;
  expiresAt: string;
}

export interface UserResponse {
  id: string;
  name: string;
  email: string;
  designation?: string;
  organization?: string;
  role: string;
  status: string;
  createdAt: string;
}

export interface VideoResponse {
  mediaType?: 'VIDEO' | 'IMAGE';
  id: string;
  videoName: string;
  originalFileName: string;
  fileSize: number;
  fileHash: string;
  status: string;
  analysisStatus: 'PENDING' | 'PROCESSING' | 'COMPLETED' | 'FAILED';
  uploadTime: string;
}

export interface ArtifactResponse {
  type: string;
  detected: boolean;
  confidence: number | null;
  remarks: string | null;
}

export interface HeatmapResponse {
  frameNumber: number;
  imagePath: string;
  description: string | null;
}

export interface AnalysisResponse {
  id: string;
  videoId: string;
  prediction: 'REAL' | 'FAKE';
  confidence: number;
  processingTime: number | null;
  modelVersion: string | null;
  createdAt: string;
  artifacts: ArtifactResponse[];
  heatmaps: HeatmapResponse[];
}

export interface DashboardResponse {
  totalVideos: number;
  realVideos: number;
  fakeVideos: number;
  pendingAnalysis: number;
  averageConfidence: number;
  recentUploads: VideoResponse[];
  artifactFrequency: Record<string, number>;
  monthlyStatistics?: Record<string, number>;
}

export interface AuditLogEntry {
  id: string;
  timestamp: string;
  userId: string;
  userName: string;
  action: string;
  ip: string;
  userAgent: string;
}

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

const delay = (ms: number) => new Promise((res) => setTimeout(res, ms));
const rand = (min: number, max: number) => Math.random() * (max - min) + min;

const MOCK_USERS: UserResponse[] = [
  { id: 'u1', name: 'Alex Morgan', email: 'alex@deepshield.io', designation: 'Senior Investigator', organization: 'FBI Digital Forensics', role: 'INVESTIGATOR', status: 'ACTIVE', createdAt: '2024-09-12T08:00:00Z' },
  { id: 'u2', name: 'Sarah Chen', email: 'sarah@deepshield.io', designation: 'Lead Analyst', organization: 'NIST', role: 'ANALYST', status: 'ACTIVE', createdAt: '2024-10-01T10:00:00Z' },
  { id: 'u3', name: 'Marcus Williams', email: 'marcus@deepshield.io', designation: 'Platform Admin', organization: 'DeepShield', role: 'ADMIN', status: 'ACTIVE', createdAt: '2024-08-01T09:00:00Z' },
  { id: 'u4', name: 'Priya Sharma', email: 'priya@deepshield.io', designation: 'Digital Forensics Expert', organization: 'Interpol', role: 'INVESTIGATOR', status: 'ACTIVE', createdAt: '2024-11-15T14:00:00Z' },
  { id: 'u5', name: 'James O\'Brien', email: 'james@deepshield.io', designation: 'Multimedia Analyst', organization: 'Reuters', role: 'ANALYST', status: 'SUSPENDED', createdAt: '2024-12-01T11:00:00Z' },
];

const MOCK_VIDEOS: VideoResponse[] = [
  { id: 'v1', videoName: 'senate_hearing_clip_2024.mp4', originalFileName: 'senate_hearing_clip_2024.mp4', fileSize: 47283948, fileHash: 'sha256:a3f2b1c...', status: 'COMPLETED', analysisStatus: 'COMPLETED', uploadTime: '2025-01-15T09:23:00Z' },
  { id: 'v2', videoName: 'press_conference_excerpt.mp4', originalFileName: 'press_conference_excerpt.mp4', fileSize: 23498234, fileHash: 'sha256:b4e5d6f...', status: 'COMPLETED', analysisStatus: 'COMPLETED', uploadTime: '2025-01-14T14:12:00Z' },
  { id: 'v3', videoName: 'deposition_recording.avi', originalFileName: 'deposition_recording.avi', fileSize: 89234567, fileHash: 'sha256:c7f8g9h...', status: 'PROCESSING', analysisStatus: 'PROCESSING', uploadTime: '2025-01-15T11:45:00Z' },
  { id: 'v4', videoName: 'witness_testimony.mp4', originalFileName: 'witness_testimony.mp4', fileSize: 34567890, fileHash: 'sha256:d0i1j2k...', status: 'COMPLETED', analysisStatus: 'COMPLETED', uploadTime: '2025-01-13T16:30:00Z' },
  { id: 'v5', videoName: 'evidence_footage_03.mp4', originalFileName: 'evidence_footage_03.mp4', fileSize: 12345678, fileHash: 'sha256:e3l4m5n...', status: 'PENDING', analysisStatus: 'PENDING', uploadTime: '2025-01-15T13:00:00Z' },
  { id: 'v6', videoName: 'surveillance_cam_north.mp4', originalFileName: 'surveillance_cam_north.mp4', fileSize: 67890123, fileHash: 'sha256:f6o7p8q...', status: 'COMPLETED', analysisStatus: 'COMPLETED', uploadTime: '2025-01-12T08:00:00Z' },
];

const MOCK_ANALYSES: Record<string, AnalysisResponse> = {
  v1: {
    id: 'a1', videoId: 'v1', prediction: 'FAKE', confidence: 0.947, processingTime: 23400, modelVersion: 'DeepShield-v2.3.1', createdAt: '2025-01-15T09:45:00Z',
    artifacts: [
      { type: 'Lighting Inconsistency', detected: true, confidence: 0.91, remarks: 'Unnatural light gradient detected around left facial boundary' },
      { type: 'Blending Artifact', detected: true, confidence: 0.88, remarks: 'GAN blending seam visible at 720–840ms' },
      { type: 'Frequency Anomaly (DCT)', detected: true, confidence: 0.96, remarks: 'High-frequency DCT coefficients suppressed — hallmark of GAN output' },
      { type: 'Eye Blink Pattern', detected: true, confidence: 0.79, remarks: 'Blink frequency 42% below natural baseline; synthetic eye texture' },
      { type: 'Head Pose Drift', detected: false, confidence: 0.12, remarks: 'Head pose within natural movement envelope' },
    ],
    heatmaps: [
      { frameNumber: 48, imagePath: 'https://images.unsplash.com/photo-1677442136019-21780ecad995?w=400&h=225&fit=crop&auto=format', description: 'Facial boundary manipulation detected' },
      { frameNumber: 112, imagePath: 'https://images.unsplash.com/photo-1620712943543-bcc4688e7485?w=400&h=225&fit=crop&auto=format', description: 'Eye region synthetic texture' },
      { frameNumber: 204, imagePath: 'https://images.unsplash.com/photo-1580927752452-89d86da3fa0a?w=400&h=225&fit=crop&auto=format', description: 'Blending seam prominent at frame 204' },
      { frameNumber: 318, imagePath: 'https://images.unsplash.com/photo-1518770660439-4636190af475?w=400&h=225&fit=crop&auto=format', description: 'Frequency suppression most severe' },
    ],
  },
  v2: {
    id: 'a2', videoId: 'v2', prediction: 'REAL', confidence: 0.882, processingTime: 14200, modelVersion: 'DeepShield-v2.3.1', createdAt: '2025-01-14T14:35:00Z',
    artifacts: [
      { type: 'Lighting Inconsistency', detected: false, confidence: 0.08, remarks: 'Natural lighting conditions throughout' },
      { type: 'Blending Artifact', detected: false, confidence: 0.04, remarks: 'No blending artifacts detected' },
      { type: 'Frequency Anomaly (DCT)', detected: false, confidence: 0.11, remarks: 'DCT coefficients within natural range' },
      { type: 'Eye Blink Pattern', detected: false, confidence: 0.09, remarks: 'Normal blink pattern' },
      { type: 'Head Pose Drift', detected: false, confidence: 0.06, remarks: 'Natural head movement' },
    ],
    heatmaps: [],
  },
  v4: {
    id: 'a4', videoId: 'v4', prediction: 'FAKE', confidence: 0.731, processingTime: 18900, modelVersion: 'DeepShield-v2.3.1', createdAt: '2025-01-13T16:52:00Z',
    artifacts: [
      { type: 'Lighting Inconsistency', detected: false, confidence: 0.22, remarks: null },
      { type: 'Blending Artifact', detected: true, confidence: 0.68, remarks: 'Subtle blending artifact at hairline' },
      { type: 'Frequency Anomaly (DCT)', detected: true, confidence: 0.74, remarks: 'Moderate DCT suppression consistent with face-swap' },
      { type: 'Eye Blink Pattern', detected: true, confidence: 0.61, remarks: 'Irregular micro-expression timing' },
      { type: 'Head Pose Drift', detected: false, confidence: 0.18, remarks: null },
    ],
    heatmaps: [
      { frameNumber: 72, imagePath: 'https://images.unsplash.com/photo-1677442136019-21780ecad995?w=400&h=225&fit=crop&auto=format', description: 'Hairline blending zone' },
      { frameNumber: 156, imagePath: 'https://images.unsplash.com/photo-1620712943543-bcc4688e7485?w=400&h=225&fit=crop&auto=format', description: 'Eye region irregularity' },
    ],
  },
  v6: {
    id: 'a6', videoId: 'v6', prediction: 'REAL', confidence: 0.943, processingTime: 31200, modelVersion: 'DeepShield-v2.3.1', createdAt: '2025-01-12T08:24:00Z',
    artifacts: [
      { type: 'Lighting Inconsistency', detected: false, confidence: 0.05, remarks: null },
      { type: 'Blending Artifact', detected: false, confidence: 0.03, remarks: null },
      { type: 'Frequency Anomaly (DCT)', detected: false, confidence: 0.07, remarks: null },
      { type: 'Eye Blink Pattern', detected: false, confidence: 0.04, remarks: null },
      { type: 'Head Pose Drift', detected: false, confidence: 0.05, remarks: null },
    ],
    heatmaps: [],
  },
};

const MOCK_DASHBOARD: DashboardResponse = {
  totalVideos: 48,
  realVideos: 31,
  fakeVideos: 14,
  pendingAnalysis: 3,
  averageConfidence: 0.887,
  recentUploads: MOCK_VIDEOS.slice(0, 5),
  artifactFrequency: {
    'Frequency Anomaly (DCT)': 12,
    'Eye Blink Pattern': 9,
    'Blending Artifact': 8,
    'Lighting Inconsistency': 6,
    'Head Pose Drift': 3,
  },
  monthlyStatistics: {
    'Aug 2024': 3, 'Sep 2024': 5, 'Oct 2024': 7, 'Nov 2024': 9,
    'Dec 2024': 11, 'Jan 2025': 13,
  },
};

const MOCK_AUDIT_LOG: AuditLogEntry[] = [
  { id: 'al1', timestamp: '2025-01-15T13:04:22Z', userId: 'u1', userName: 'Alex Morgan', action: 'UPLOAD_VIDEO', ip: '192.168.1.104', userAgent: 'Mozilla/5.0 (Macintosh)' },
  { id: 'al2', timestamp: '2025-01-15T12:51:09Z', userId: 'u2', userName: 'Sarah Chen', action: 'VIEW_REPORT', ip: '10.0.0.52', userAgent: 'Mozilla/5.0 (Windows NT 10.0)' },
  { id: 'al3', timestamp: '2025-01-15T12:30:00Z', userId: 'u3', userName: 'Marcus Williams', action: 'USER_SUSPEND', ip: '172.16.0.1', userAgent: 'Mozilla/5.0 (Linux)' },
  { id: 'al4', timestamp: '2025-01-15T11:45:33Z', userId: 'u1', userName: 'Alex Morgan', action: 'RUN_ANALYSIS', ip: '192.168.1.104', userAgent: 'Mozilla/5.0 (Macintosh)' },
  { id: 'al5', timestamp: '2025-01-15T11:12:17Z', userId: 'u4', userName: 'Priya Sharma', action: 'UPLOAD_VIDEO', ip: '203.0.113.45', userAgent: 'Mozilla/5.0 (iPad)' },
  { id: 'al6', timestamp: '2025-01-15T10:58:44Z', userId: 'u2', userName: 'Sarah Chen', action: 'DOWNLOAD_REPORT', ip: '10.0.0.52', userAgent: 'Mozilla/5.0 (Windows NT 10.0)' },
  { id: 'al7', timestamp: '2025-01-15T10:33:00Z', userId: 'u3', userName: 'Marcus Williams', action: 'LOGIN', ip: '172.16.0.1', userAgent: 'Mozilla/5.0 (Linux)' },
  { id: 'al8', timestamp: '2025-01-15T09:45:00Z', userId: 'u1', userName: 'Alex Morgan', action: 'LOGIN', ip: '192.168.1.104', userAgent: 'Mozilla/5.0 (Macintosh)' },
];

export const mockAuth = {
  async login(req: LoginRequest): Promise<{ token: TokenResponse; user: UserResponse }> {
    await delay(rand(600, 1000));
    const user = MOCK_USERS.find((u) => u.email === req.email) ?? MOCK_USERS[0];
    return {
      token: { accessToken: 'mock_access_token_' + user.id, refreshToken: 'mock_refresh_' + user.id, tokenType: 'Bearer', expiresAt: new Date(Date.now() + 3600000).toISOString() },
      user,
    };
  },
  async register(req: RegisterRequest): Promise<{ token: TokenResponse; user: UserResponse }> {
    await delay(rand(800, 1200));
    const newUser: UserResponse = { id: 'u_new', name: req.name, email: req.email, designation: req.designation, organization: req.organization, role: req.role ?? 'ANALYST', status: 'ACTIVE', createdAt: new Date().toISOString() };
    return { token: { accessToken: 'mock_access_token_new', refreshToken: 'mock_refresh_new', tokenType: 'Bearer', expiresAt: new Date(Date.now() + 3600000).toISOString() }, user: newUser };
  },
  async refreshToken(_refreshToken: string): Promise<TokenResponse> {
    await delay(400);
    return { accessToken: 'mock_access_token_refreshed', refreshToken: 'mock_refresh_refreshed', tokenType: 'Bearer', expiresAt: new Date(Date.now() + 3600000).toISOString() };
  },
  async requestPasswordReset(_email: string): Promise<void> {
    await delay(rand(600, 900));
  },
  async resetPassword(_token: string, _newPassword: string): Promise<void> {
    await delay(rand(600, 900));
  },
};

export const mockVideos = {
  async list(): Promise<VideoResponse[]> {
    await delay(rand(400, 800));
    return MOCK_VIDEOS;
  },
  async upload(_file: File, _onProgress: (pct: number) => void): Promise<VideoResponse> {
    for (let i = 0; i <= 100; i += 10) {
      await delay(rand(100, 200));
      _onProgress(i);
    }
    const newVideo: VideoResponse = {
      id: 'v_new_' + Date.now(),
      videoName: _file.name,
      originalFileName: _file.name,
      fileSize: _file.size,
      fileHash: 'sha256:mock_hash',
      status: 'PENDING',
      analysisStatus: 'PENDING',
      uploadTime: new Date().toISOString(),
    };
    return newVideo;
  },
  async analyze(videoId: string): Promise<AnalysisResponse> {
    await delay(rand(800, 1200));
    return MOCK_ANALYSES[videoId] ?? MOCK_ANALYSES['v1'];
  },
  async getAnalysis(videoId: string): Promise<AnalysisResponse | null> {
    await delay(rand(400, 700));
    return MOCK_ANALYSES[videoId] ?? null;
  },
  async getById(videoId: string): Promise<VideoResponse | null> {
    await delay(rand(300, 600));
    return MOCK_VIDEOS.find((v) => v.id === videoId) ?? null;
  },
};

export const mockAdmin = {
  async getDashboard(): Promise<DashboardResponse> {
    await delay(rand(500, 900));
    return MOCK_DASHBOARD;
  },
  async getUsers(): Promise<UserResponse[]> {
    await delay(rand(400, 700));
    return MOCK_USERS;
  },
  async getAllVideos(): Promise<VideoResponse[]> {
    await delay(rand(400, 800));
    return MOCK_VIDEOS;
  },
  async getAuditLog(): Promise<AuditLogEntry[]> {
    await delay(rand(400, 700));
    return MOCK_AUDIT_LOG;
  },
};

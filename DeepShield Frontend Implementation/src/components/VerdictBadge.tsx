import { useEffect, useState } from 'react';
import { videosApi } from '../api/client';
import type { AnalysisResponse, VideoResponse } from '../types/api';

export function VerdictBadge({ videoId, status }: { videoId: string; status: VideoResponse['analysisStatus'] }) {
  const [analysis, setAnalysis] = useState<AnalysisResponse | null>(null);

  useEffect(() => {
    if (status === 'COMPLETED') {
      videosApi.getAnalysis(videoId).then(setAnalysis).catch(() => {});
    }
  }, [videoId, status]);

  if (status !== 'COMPLETED' || !analysis) {
    return <span className="text-xs text-text-muted">—</span>;
  }

  return (
    <span className={`text-xs font-bold px-2 py-0.5 rounded ${analysis.prediction === 'FAKE' ? 'text-accent-alert bg-accent-alert/10' : 'text-accent-trust bg-accent-trust/10'}`}>
      {analysis.prediction} {(analysis.confidence * 100).toFixed(1)}%
    </span>
  );
}

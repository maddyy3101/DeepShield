import { useCallback, useState } from 'react';
import { useParams, Link, Navigate } from 'react-router-dom';
import { ArrowLeft, AlertTriangle, RotateCcw } from 'lucide-react';
import { videosApi } from '../../api/client';
import { useApiQuery } from '../../hooks/useApiQuery';
import { useAuthStore } from '../../store/authStore';
import type { HeatmapResponse } from '../../types/api';

const inferenceImageUrl = (path: string) => path.startsWith('http')
  ? path
  : `${import.meta.env.VITE_INFERENCE_URL ?? 'http://localhost:8000'}/${path.replace(/^\//, '')}`;

function frameScore(heatmap: HeatmapResponse): number | null {
  if (!heatmap.description) return null;
  try {
    const score = JSON.parse(heatmap.description).score;
    return typeof score === 'number' ? Math.max(0, Math.min(1, score)) : null;
  } catch {
    return null;
  }
}

function originalPath(path: string) {
  return path.replace(/\.png(?=($|\?))/, '_original.png');
}

export default function FrameAnalysis({ individual = false }: { individual?: boolean }) {
  const { id } = useParams();
  const userType = useAuthStore((state) => state.userType);
  if (!individual && userType === 'individual') {
    return <Navigate to={`/individual/reports/${id}/frames`} replace />;
  }

  const reportPath = individual ? `/individual/reports/${id}` : `/app/cases/${id}`;
  return <FrameViewer key={id} id={id} reportPath={reportPath} />;
}

function FrameViewer({ id, reportPath }: { id?: string; reportPath: string }) {
  const fetchAnalysis = useCallback(async () => {
    if (!id) throw new Error('Missing analysis ID');
    const media = await videosApi.getById(id);
    return media?.mediaType === 'IMAGE'
      ? { id, isPhoto: true, analysis: null }
      : { id, isPhoto: false, analysis: await videosApi.getAnalysis(id) };
  }, [id]);
  const { data, loading, error, reload } = useApiQuery(fetchAnalysis);
  const analysis = data?.id === id ? data?.analysis : null;
  const [selected, setSelected] = useState(0);
  const [viewMode, setViewMode] = useState<'original' | 'heatmap' | 'split'>('original');

  const frames = analysis?.heatmaps ?? [];
  const activeIndex = Math.min(selected, Math.max(0, frames.length - 1));
  const frame = frames[activeIndex];
  const score = frame ? frameScore(frame) : null;
  const suspicious = score != null && score >= 0.5;
  const signalRows = (analysis?.artifacts ?? []).map((artifact) => ({
    label: artifact.type.replace(/_/g, ' '), value: artifact.confidence,
  }));
  const showOriginalFallback = (event: React.SyntheticEvent<HTMLImageElement>) => {
    event.currentTarget.onerror = null;
    event.currentTarget.src = inferenceImageUrl(frame!.imagePath);
  };

  if (data?.id === id && data?.isPhoto) return <Navigate to={reportPath} replace />;

  return (
    <div className="max-w-7xl mx-auto px-6 py-10">
      <div className="flex items-center gap-3 mb-6">
        <Link to={reportPath} className="flex items-center gap-1.5 text-sm text-text-muted hover:text-text-primary transition-colors">
          <ArrowLeft size={15} /> Back to report
        </Link>
        <span className="text-border-subtle">/</span><span className="text-sm text-text-primary">Frame-by-frame analysis</span>
      </div>
      <h1 className="font-['Space_Grotesk'] text-2xl font-bold mb-2">Frame-by-frame analysis</h1>
      <p className="text-sm text-text-muted mb-8">
        {loading ? 'Loading…' : `${frames.length} model-selected frames · scores from the DFDC classifier`}
      </p>

      {error ? (
        <div className="p-8 rounded-xl bg-bg-surface border border-accent-alert/30 text-center max-w-md mx-auto my-10">
          <AlertTriangle size={32} className="text-accent-alert mx-auto mb-3" /><p className="text-sm text-text-primary mb-4">{error}</p>
          <button onClick={reload} className="inline-flex items-center gap-2 px-4 py-2 bg-accent-alert text-white text-xs font-semibold rounded-lg hover:bg-red-600 transition-colors"><RotateCcw size={14} /> Retry</button>
        </div>
      ) : !frame ? (
        <div className="p-8 rounded-xl bg-bg-surface border border-border-subtle text-center text-sm text-text-muted">No model frames are available for this analysis.</div>
      ) : (
        <div className="grid lg:grid-cols-3 gap-6">
          <div className="lg:col-span-2">
            <div className="flex gap-2 mb-3">
              {(['original', 'heatmap', 'split'] as const).map((mode) => <button key={mode} onClick={() => setViewMode(mode)} className={`text-xs px-3 py-1.5 rounded-lg font-medium transition-colors ${viewMode === mode ? 'bg-accent-alert text-white' : 'bg-bg-surface border border-border-subtle text-text-muted hover:text-text-primary'}`}>{mode.charAt(0).toUpperCase() + mode.slice(1)}</button>)}
            </div>
            <div className="relative rounded-2xl overflow-hidden aspect-video bg-bg-surface-alt">
              {viewMode === 'original' && <img src={inferenceImageUrl(originalPath(frame.imagePath))} onError={showOriginalFallback} alt={`Original face crop from frame ${frame.frameNumber}`} className="w-full h-full object-contain" />}
              {viewMode === 'heatmap' && <img src={inferenceImageUrl(frame.imagePath)} alt={`Grad-CAM heatmap for frame ${frame.frameNumber}`} className="w-full h-full object-contain" />}
              {viewMode === 'split' && <>
                <img src={inferenceImageUrl(frame.imagePath)} alt={`Grad-CAM heatmap for frame ${frame.frameNumber}`} className="absolute inset-0 w-full h-full object-contain" />
                <div className="absolute inset-y-0 left-0 w-1/2 overflow-hidden"><img src={inferenceImageUrl(originalPath(frame.imagePath))} onError={showOriginalFallback} alt={`Original face crop from frame ${frame.frameNumber}`} className="w-[200%] max-w-none h-full object-contain object-left" /></div>
                <div className="absolute inset-y-0 left-1/2 w-0.5 bg-accent-alert" />
              </>}
              <div className="absolute bottom-0 left-0 right-0 p-4 bg-gradient-to-t from-bg-base to-transparent flex items-center justify-between"><span className="text-xs font-medium">Frame #{frame.frameNumber}</span>{score != null && <span className={`text-xs font-bold px-2 py-0.5 rounded ${suspicious ? 'text-accent-alert bg-accent-alert/10' : 'text-accent-trust bg-accent-trust/10'}`}>{suspicious ? 'SUSPICIOUS' : 'LOW SIGNAL'} — {Math.round(score * 100)}%</span>}</div>
            </div>
            <div className="mt-4 relative"><div className="flex gap-1.5 overflow-x-auto pb-2">{frames.map((item, index) => { const itemScore = frameScore(item); return <button key={item.frameNumber} data-no-glow onClick={() => setSelected(index)} className={`relative flex-shrink-0 rounded-lg overflow-hidden border-2 transition-colors ${index === activeIndex ? 'border-accent-alert' : (itemScore ?? 0) >= .5 ? 'border-accent-warn/60 hover:border-accent-warn' : 'border-border-subtle hover:border-text-muted'}`} style={{ width: 64, height: 36 }}><img src={inferenceImageUrl(item.imagePath)} alt={`Frame ${item.frameNumber}`} className="w-full h-full object-cover" /></button>; })}</div></div>
          </div>
          <div className="space-y-4">
            <div className={`p-5 rounded-xl border ${suspicious ? 'border-accent-alert/30 bg-accent-alert/5' : 'border-border-subtle bg-bg-surface'}`}>
              <h3 className="font-['Space_Grotesk'] font-bold text-base mb-3">Frame #{frame.frameNumber}</h3>
              <div className="space-y-3"><div><div className="flex justify-between text-xs mb-1"><span className="text-text-muted">DFDC manipulation score</span><span className={`font-bold ${suspicious ? 'text-accent-alert' : 'text-accent-trust'}`}>{score == null ? 'Unavailable' : `${Math.round(score * 100)}%`}</span></div><div className="h-1.5 bg-bg-surface-alt rounded-full overflow-hidden"><div className="h-full rounded-full transition-all duration-500" style={{ width: `${Math.round((score ?? 0) * 100)}%`, backgroundColor: suspicious ? '#E11D2E' : '#22D3EE' }} /></div></div>
              {signalRows.map((signal) => <div key={signal.label}><div className="flex justify-between text-xs mb-1"><span className="text-text-muted">{signal.label} signal</span><span className="text-text-primary">{signal.value == null ? '—' : `${Math.round(signal.value * 100)}%`}</span></div><div className="h-1 bg-bg-surface-alt rounded-full overflow-hidden"><div className="h-full rounded-full bg-border-subtle" style={{ width: `${Math.round((signal.value ?? 0) * 100)}%` }} /></div></div>)}</div>
            </div>
            <div className="p-4 rounded-xl bg-bg-surface border border-border-subtle"><p className="text-xs text-text-muted mb-2 font-medium">Model-selected frames</p><div className="space-y-1.5">{frames.map((item, index) => { const itemScore = frameScore(item); return <button key={item.frameNumber} onClick={() => setSelected(index)} className="w-full flex items-center justify-between text-xs p-2 rounded-lg hover:bg-bg-surface-alt transition-colors"><span className="text-text-muted">Frame #{item.frameNumber}</span><span className={(itemScore ?? 0) >= .5 ? 'text-accent-alert font-bold' : 'text-accent-trust font-bold'}>{itemScore == null ? '—' : `${Math.round(itemScore * 100)}%`}</span></button>; })}</div></div>
          </div>
        </div>
      )}
    </div>
  );
}

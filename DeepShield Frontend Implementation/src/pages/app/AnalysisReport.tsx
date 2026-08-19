import { useEffect, useState, useRef, useCallback } from 'react';
import { useParams, Link } from 'react-router-dom';
import { motion } from 'framer-motion';
import { Download, Layers, ChevronRight, CheckCircle2, XCircle, AlertCircle, RotateCcw } from 'lucide-react';
import { videosApi, reportsApi } from '../../api/client';
import { useApiQuery } from '../../hooks/useApiQuery';
import { getErrorMessage } from '../../api/errorMessage';
import type { AnalysisResponse, ArtifactResponse } from '../../types/api';

const inferenceImageUrl = (path: string) => path.startsWith('http')
  ? path
  : `${import.meta.env.VITE_INFERENCE_URL ?? 'http://localhost:8000'}/${path.replace(/^\//, '')}`;
const originalImageUrl = (path: string) => inferenceImageUrl(path.replace(/\.png(?=($|\?))/, '_original.png'));

function ConfidenceGauge({ value, prediction }: { value: number; prediction: 'REAL' | 'FAKE' }) {
  const pct = Math.round(Math.min(1, Math.max(0, value)) * 100);
  const color = prediction === 'FAKE' ? '#E11D2E' : '#22D3EE';
  const r = 80;
  const circ = 2 * Math.PI * r;
  const [animated, setAnimated] = useState(0);

  useEffect(() => {
    const t = setTimeout(() => setAnimated(pct), 100);
    return () => clearTimeout(t);
  }, [pct]);

  // Use a full-length dash with an equally long gap.  The previous 75%/25%
  // dash pattern merely rotated a fixed-size arc, so the visual did not
  // represent the displayed confidence.
  const offset = circ * (1 - animated / 100);

  return (
    <div className="relative w-52 h-52 mx-auto">
      <svg viewBox="0 0 200 200" className="w-full h-full -rotate-[135deg]">
        <circle cx="100" cy="100" r={r} fill="none" stroke="#242832" strokeWidth="14" />
        <circle
          cx="100" cy="100" r={r} fill="none"
          stroke={color}
          strokeWidth="14"
          strokeDasharray={`${circ} ${circ}`}
          strokeDashoffset={offset}
          strokeLinecap="round"
          style={{ transition: 'stroke-dashoffset 0.8s cubic-bezier(0.16, 1, 0.3, 1)' }}
        />
      </svg>
      <div className="absolute inset-0 flex flex-col items-center justify-center">
        <span className="font-['Space_Grotesk'] text-4xl font-bold" style={{ color }}>{animated}%</span>
        <span className="text-xs text-text-muted mt-1">confidence</span>
      </div>
    </div>
  );
}

function ArtifactCard({ a }: { a: ArtifactResponse }) {
  const pct = a.confidence != null ? Math.round(a.confidence * 100) : 0;
  const isSignal = a.remarks?.toLowerCase().includes('signal');
  return (
    <div className={`p-5 rounded-xl border transition-colors ${a.detected ? 'border-accent-alert/30 bg-accent-alert/5' : 'border-border-subtle bg-bg-surface'}`}>
      <div className="flex items-start justify-between mb-3">
        <div className="flex items-center gap-2">
          {a.detected ? <XCircle size={16} className="text-accent-alert flex-shrink-0" /> : <CheckCircle2 size={16} className="text-accent-trust flex-shrink-0" />}
          <h4 className="text-sm font-semibold text-text-primary">{a.type}</h4>
        </div>
        <span className={`text-xs font-bold px-2 py-0.5 rounded ${a.detected ? 'text-accent-alert bg-accent-alert/10' : 'text-accent-trust bg-accent-trust/10'}`}>
          {a.detected ? 'DETECTED' : 'CLEAN'}
        </span>
      </div>
      <div className="mb-2.5">
        <div className="flex items-center justify-between mb-1">
          <span className="text-xs text-text-muted">{isSignal ? 'Signal score' : 'Confidence'}</span>
          <span className="text-xs font-medium text-text-primary">{pct}%</span>
        </div>
        <div className="h-1.5 bg-bg-surface-alt rounded-full overflow-hidden">
          <motion.div
            className="h-full rounded-full"
            style={{ backgroundColor: a.detected ? '#E11D2E' : '#22D3EE' }}
            initial={{ width: 0 }}
            animate={{ width: `${pct}%` }}
            transition={{ duration: 0.7, ease: 'easeOut' }}
          />
        </div>
      </div>
      {a.remarks && <p className="text-xs text-text-muted leading-relaxed">{a.remarks}</p>}
    </div>
  );
}

function HeatmapViewer({ heatmaps }: { heatmaps: AnalysisResponse['heatmaps'] }) {
  const [selected, setSelected] = useState(0);
  const [sliderX, setSliderX] = useState(50);
  const [mode, setMode] = useState<'overlay' | 'split'>('overlay');
  const containerRef = useRef<HTMLDivElement>(null);

  if (heatmaps.length === 0) return null;
  const h = heatmaps[selected];

  const handleSliderMove = (e: React.MouseEvent) => {
    if (!containerRef.current) return;
    const rect = containerRef.current.getBoundingClientRect();
    setSliderX(Math.max(10, Math.min(90, ((e.clientX - rect.left) / rect.width) * 100)));
  };

  return (
    <div>
      <div className="flex gap-2 mb-4">
        {(['overlay', 'split'] as const).map((m) => (
          <button key={m} onClick={() => setMode(m)} className={`text-xs px-3 py-1 rounded-lg ${mode === m ? 'bg-accent-alert text-white' : 'bg-bg-surface border border-border-subtle text-text-muted'}`}>
            {m === 'overlay' ? 'Heatmap overlay' : 'Split slider'}
          </button>
        ))}
      </div>
      <div
        ref={containerRef}
        className="relative rounded-xl overflow-hidden aspect-video bg-bg-surface-alt cursor-ew-resize"
        onMouseMove={mode === 'split' ? handleSliderMove : undefined}
      >
        {mode === 'overlay' && <img src={inferenceImageUrl(h.imagePath)} alt={`Grad-CAM heatmap for frame ${h.frameNumber}`} className="w-full h-full object-contain" />}
        {mode === 'split' && (
          <>
            <img src={inferenceImageUrl(h.imagePath)} alt={`Grad-CAM heatmap for frame ${h.frameNumber}`} className="absolute inset-0 w-full h-full object-contain" />
            <div className="absolute inset-0 overflow-hidden" style={{ clipPath: `inset(0 ${100 - sliderX}% 0 0)` }}>
              <img src={originalImageUrl(h.imagePath)} onError={(event) => { event.currentTarget.onerror = null; event.currentTarget.src = inferenceImageUrl(h.imagePath); }} alt={`Original face crop from frame ${h.frameNumber}`} className="w-full h-full object-contain" />
            </div>
            <div className="absolute top-0 bottom-0" style={{ left: `${sliderX}%`, width: 2, backgroundColor: '#E11D2E', transform: 'translateX(-50%)' }}>
              <div className="absolute top-1/2 left-1/2 -translate-x-1/2 -translate-y-1/2 w-6 h-6 rounded-full bg-accent-alert border-2 border-white" />
            </div>
          </>
        )}
        <div className="absolute top-3 left-3 bg-bg-base/80 backdrop-blur-sm text-xs px-2 py-1 rounded text-text-muted">
          Frame #{h.frameNumber}
        </div>
      </div>
      <p className="text-xs text-text-muted mt-2">Grad-CAM overlay generated from the face crop analysed by the DFDC classifier.</p>
      <div className="grid grid-cols-4 gap-2 mt-4">
        {heatmaps.map((hm, i) => (
          <button
            key={i}
            onClick={() => setSelected(i)}
            className={`rounded-lg overflow-hidden aspect-video border-2 transition-colors ${i === selected ? 'border-accent-alert' : 'border-border-subtle hover:border-text-muted'}`}
          >
            <img src={inferenceImageUrl(hm.imagePath)} alt={`Frame ${hm.frameNumber}`} className="w-full h-full object-cover" />
          </button>
        ))}
      </div>
    </div>
  );
}

export default function AnalysisReport() {
  const { id } = useParams();
  const fetchAnalysis = useCallback(() => {
    if (!id) return Promise.reject(new Error('Missing analysis ID'));
    return videosApi.getAnalysis(id);
  }, [id]);

  const { data: analysis, loading, error, reload } = useApiQuery(fetchAnalysis);
  const [downloading, setDownloading] = useState(false);
  const [downloadErr, setDownloadErr] = useState('');

  const handleDownloadPdf = async () => {
    if (!id) return;
    setDownloading(true);
    setDownloadErr('');
    try {
      const blob = await reportsApi.downloadPdf(id);
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = `deepshield-report-${id}.pdf`;
      document.body.appendChild(a);
      a.click();
      a.remove();
      URL.revokeObjectURL(url);
    } catch (err) {
      setDownloadErr(getErrorMessage(err));
    } finally {
      setDownloading(false);
    }
  };

  if (loading) return (
    <div className="max-w-5xl mx-auto px-6 py-10">
      <div className="h-64 bg-bg-surface rounded-2xl animate-pulse mb-6" />
      <div className="grid grid-cols-2 gap-4">{[...Array(4)].map((_, i) => <div key={i} className="h-24 bg-bg-surface rounded-xl animate-pulse" />)}</div>
    </div>
  );

  if (error) return (
    <div className="max-w-5xl mx-auto px-6 py-10 text-center">
      <div className="p-8 rounded-xl bg-bg-surface border border-accent-alert/30 max-w-md mx-auto my-10">
        <AlertCircle size={36} className="text-accent-alert mx-auto mb-3" />
        <p className="text-sm text-text-primary mb-4">{error}</p>
        <button
          onClick={reload}
          className="inline-flex items-center gap-2 px-4 py-2 bg-accent-alert text-white text-xs font-semibold rounded-lg hover:bg-red-600 transition-colors"
        >
          <RotateCcw size={14} /> Retry
        </button>
      </div>
    </div>
  );

  if (!analysis) return (
    <div className="max-w-5xl mx-auto px-6 py-10 text-center">
      <AlertCircle size={48} className="text-accent-warn mx-auto mb-4" />
      <h2 className="font-['Space_Grotesk'] text-2xl font-bold mb-2">No analysis found</h2>
      <p className="text-text-muted mb-6">This case may still be processing or doesn't have a completed analysis yet.</p>
      <Link to="/app/cases" className="text-accent-trust hover:underline text-sm">← Back to cases</Link>
    </div>
  );

  const isFake = analysis.prediction === 'FAKE';
  const topArtifact = analysis.artifacts.filter((a) => a.detected).sort((a, b) => (b.confidence ?? 0) - (a.confidence ?? 0))[0];

  return (
    <div className="max-w-5xl mx-auto px-6 py-10">
      <div className="flex items-center gap-2 mb-6 text-sm text-text-muted">
        <Link to="/app/cases" className="hover:text-text-primary">Cases</Link>
        <span>/</span>
        <span className="text-text-primary">Report #{id}</span>
      </div>

      {/* Verdict hero */}
      <div className={`p-8 rounded-2xl border mb-6 ${isFake ? 'border-accent-alert/30 bg-accent-alert/5' : 'border-accent-trust/30 bg-accent-trust/5'}`}>
        <div className="grid md:grid-cols-2 gap-8 items-center">
          <div>
            <div className={`inline-flex items-center gap-2 text-xs font-bold uppercase tracking-widest px-3 py-1 rounded-full mb-5 ${isFake ? 'bg-accent-alert/10 text-accent-alert' : 'bg-accent-trust/10 text-accent-trust'}`}>
              <span className={`w-2 h-2 rounded-full ${isFake ? 'bg-accent-alert animate-pulse' : 'bg-accent-trust'}`} />
              {analysis.prediction}
            </div>
            <h1 className="font-['Space_Grotesk'] text-4xl font-bold mb-3">
              {isFake ? 'Manipulation detected' : 'No manipulation detected'}
            </h1>
            <p className="text-text-muted text-sm mb-6 leading-relaxed">
              {isFake
                ? `DeepShield's multi-branch analysis found evidence of synthetic manipulation with ${Math.round(analysis.confidence * 100)}% confidence across spatial, frequency, and temporal dimensions.`
                : `No significant manipulation artifacts detected. The media appears authentic across all analysis dimensions.`}
            </p>
            <div className="flex flex-wrap gap-4 text-sm">
              <div><span className="text-text-muted">Model</span><br /><span className="font-medium">{analysis.modelVersion}</span></div>
              <div><span className="text-text-muted">Processing time</span><br /><span className="font-medium">{analysis.processingTime ? `${(analysis.processingTime / 1000).toFixed(1)}s` : '—'}</span></div>
              <div><span className="text-text-muted">Analyzed</span><br /><span className="font-medium">{new Date(analysis.createdAt).toLocaleString()}</span></div>
            </div>
          </div>
          <div className="flex flex-col items-center">
            <ConfidenceGauge value={analysis.confidence} prediction={analysis.prediction} />
          </div>
        </div>
      </div>

      {/* Manipulation attribution — prominent */}
      {isFake && topArtifact && (
        <div className="p-6 rounded-2xl border border-accent-alert/40 bg-gradient-to-br from-accent-alert/10 to-bg-surface mb-6">
          <div className="flex items-center gap-2 mb-3">
            <Layers size={18} className="text-accent-alert" />
            <h2 className="font-['Space_Grotesk'] font-bold text-lg">Manipulation Attribution</h2>
            <span className="ml-auto text-xs text-text-muted font-medium">Primary finding</span>
          </div>
          <p className="text-text-muted text-sm mb-4">Highest deterministic artifact signal measured in the analysed frames:</p>
          <div className="flex items-center gap-4 p-4 rounded-xl bg-bg-surface border border-border-subtle">
            <div className="w-10 h-10 rounded-lg bg-accent-alert/10 flex items-center justify-center flex-shrink-0">
              <span className="text-lg">🔬</span>
            </div>
            <div>
              <p className="font-semibold text-text-primary">{topArtifact.type}</p>
              <p className="text-xs text-text-muted mt-0.5">{topArtifact.remarks}</p>
            </div>
            <div className="ml-auto text-right">
              <p className="font-['Space_Grotesk'] text-2xl font-bold text-accent-alert">{Math.round((topArtifact.confidence ?? 0) * 100)}%</p>
              <p className="text-xs text-text-muted">signal score</p>
            </div>
          </div>
        </div>
      )}

      {/* Artifact breakdown */}
      <div className="mb-8">
        <h2 className="font-['Space_Grotesk'] text-xl font-bold mb-4">Artifact breakdown</h2>
        <div className="grid sm:grid-cols-2 lg:grid-cols-3 gap-4">
          {analysis.artifacts.map((a) => <ArtifactCard key={a.type} a={a} />)}
        </div>
      </div>

      {/* Heatmaps */}
      {analysis.heatmaps.length > 0 && (
        <div className="mb-8">
          <h2 className="font-['Space_Grotesk'] text-xl font-bold mb-4">Suspicious frame heatmaps</h2>
          <div className="p-6 rounded-2xl bg-bg-surface border border-border-subtle">
            <HeatmapViewer heatmaps={analysis.heatmaps} />
          </div>
        </div>
      )}

      {/* Actions */}
      <div className="flex gap-3 flex-wrap flex-col sm:flex-row sm:items-center">
        <Link
          to={`/app/cases/${id}/frames`}
          className="inline-flex items-center gap-2 px-5 py-2.5 bg-bg-surface border border-border-subtle text-sm font-medium text-text-primary rounded-xl hover:border-text-muted transition-colors"
        >
          Frame-by-frame analysis <ChevronRight size={15} />
        </Link>
        <button
          onClick={handleDownloadPdf}
          disabled={downloading}
          className="inline-flex items-center gap-2 px-5 py-2.5 bg-accent-alert text-white text-sm font-medium rounded-xl hover:bg-red-600 transition-colors disabled:opacity-50"
        >
          <Download size={15} /> {downloading ? 'Downloading…' : 'Download PDF report'}
        </button>
        {downloadErr && <span className="text-xs text-accent-alert">{downloadErr}</span>}
      </div>
    </div>
  );
}

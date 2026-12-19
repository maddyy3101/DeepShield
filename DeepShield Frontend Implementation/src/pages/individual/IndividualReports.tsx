import { useCallback, useEffect, useState } from 'react';
import { Link, useParams, useNavigate } from 'react-router-dom';
import { motion } from 'framer-motion';
import { Download, LoaderCircle, Image, Video, Layers, ChevronRight, CheckCircle2, XCircle, FileText, Clock } from 'lucide-react';
import { videosApi } from '../../api/client';
import { PhotoMetrics } from '../../components/PhotoMetrics';
import { HeatmapViewer, PhotoVerdict } from '../../components/HeatmapViewer';
import { getErrorMessage } from '../../api/errorMessage';
import { useApiQuery } from '../../hooks/useApiQuery';
import { useReportDownload } from '../../hooks/useReportDownload';
import type { AnalysisResponse, ArtifactResponse, VideoResponse } from '../../types/api';

function ConfidenceGauge({ value, prediction }: { value: number; prediction: 'REAL' | 'FAKE' }) {
  const pct = Math.round(Math.min(1, Math.max(0, value)) * 100);
  const color = prediction === 'FAKE' ? '#E11D2E' : '#22D3EE';
  const r = 80;
  const circ = 2 * Math.PI * r;
  const [animated, setAnimated] = useState(0);
  useEffect(() => { const t = setTimeout(() => setAnimated(pct), 100); return () => clearTimeout(t); }, [pct]);
  // A full-length dash and gap make the ring length proportional to the
  // displayed confidence; a 75%/25% pattern only rotates a fixed-size arc.
  const offset = circ * (1 - animated / 100);
  return (
    <div className="relative w-48 h-48 mx-auto">
      <svg viewBox="0 0 200 200" className="w-full h-full -rotate-[135deg]">
        <circle cx="100" cy="100" r={r} fill="none" stroke="#242832" strokeWidth="14" />
        <circle cx="100" cy="100" r={r} fill="none" stroke={color} strokeWidth="14" strokeDasharray={`${circ} ${circ}`} strokeDashoffset={offset} strokeLinecap="round" style={{ transition: 'stroke-dashoffset 0.8s cubic-bezier(0.16, 1, 0.3, 1)' }} />
      </svg>
      <div className="absolute inset-0 flex flex-col items-center justify-center">
        <span className="font-['Space_Grotesk'] text-3xl font-bold" style={{ color }}>{animated}%</span>
        <span className="text-xs text-text-muted mt-1">confidence</span>
      </div>
    </div>
  );
}

function ArtifactRow({ a }: { a: ArtifactResponse }) {
  return (
    <div className={`flex items-center gap-3 p-3 rounded-lg ${a.detected ? 'bg-accent-alert/5' : 'bg-bg-surface-alt'}`}>
      {a.detected ? <XCircle size={14} className="text-accent-alert flex-shrink-0" /> : <CheckCircle2 size={14} className="text-accent-trust flex-shrink-0" />}
      <span className="text-sm text-text-primary flex-1">{a.type}</span>
      <span className={`text-xs font-bold ${a.detected ? 'text-accent-alert' : 'text-accent-trust'}`}>
        {a.confidence != null ? `${Math.round(a.confidence * 100)}%` : '—'}
      </span>
    </div>
  );
}

function ReportDetail({ analysis, isPhoto }: { analysis: AnalysisResponse; isPhoto: boolean }) {
  const { download, status, error: downloadError } = useReportDownload();
  const downloading = status === 'downloading';
  const isFake = analysis.prediction === 'FAKE';
  const topArtifact = analysis.artifacts.filter((a) => a.detected).sort((a, b) => (b.confidence ?? 0) - (a.confidence ?? 0))[0];

  return (
    <div>
      {/* Verdict */}
      <div className={`p-6 rounded-2xl border mb-5 ${isFake ? 'border-accent-alert/30 bg-accent-alert/5' : 'border-accent-trust/30 bg-accent-trust/5'}`}>
        <div className="grid sm:grid-cols-2 gap-6 items-center">
          <div>
            <span className={`inline-flex items-center gap-1.5 text-xs font-bold uppercase tracking-widest px-2.5 py-1 rounded-full mb-4 ${isFake ? 'bg-accent-alert/10 text-accent-alert' : 'bg-accent-trust/10 text-accent-trust'}`}>
              <span className={`w-1.5 h-1.5 rounded-full ${isFake ? 'bg-accent-alert animate-pulse' : 'bg-accent-trust'}`} />
              {analysis.prediction}
            </span>
            <h2 className="font-['Space_Grotesk'] text-2xl font-bold mb-2">
              {isPhoto ? 'Photo analysis' : isFake ? 'Manipulation detected' : 'No manipulation detected'}
            </h2>
            {isPhoto ? <PhotoVerdict analysis={analysis} /> : <p className="text-text-muted text-sm leading-relaxed mb-4">
              {isFake
                ? `Multi-branch analysis found evidence of synthetic manipulation with ${Math.round(analysis.confidence * 100)}% confidence.`
                : 'No significant manipulation artifacts detected across all analysis dimensions.'}
            </p>}
            <div className="text-xs text-text-muted">
              Model: {analysis.modelVersion} · {new Date(analysis.createdAt).toLocaleString()}
            </div>
          </div>
          <ConfidenceGauge value={analysis.confidence} prediction={analysis.prediction} />
        </div>
      </div>

      {/* Manipulation attribution */}
      {!isPhoto && isFake && topArtifact && (
        <div className="p-5 rounded-2xl border border-accent-alert/40 bg-gradient-to-br from-accent-alert/10 to-bg-surface mb-5">
          <div className="flex items-center gap-2 mb-3">
            <Layers size={16} className="text-accent-alert" />
            <h3 className="font-['Space_Grotesk'] font-bold text-base">Manipulation Attribution</h3>
          </div>
          <div className="flex items-center gap-3 p-3 rounded-xl bg-bg-surface border border-border-subtle">
            <span className="text-lg">🔬</span>
            <div className="flex-1">
              <p className="text-sm font-semibold text-text-primary">{topArtifact.type}</p>
              <p className="text-xs text-text-muted mt-0.5">{topArtifact.remarks}</p>
            </div>
            <div className="text-right">
              <p className="font-['Space_Grotesk'] text-xl font-bold text-accent-alert">{Math.round((topArtifact.confidence ?? 0) * 100)}%</p>
            </div>
          </div>
        </div>
      )}

      {isPhoto && (
        <div className="p-5 mb-4 rounded-2xl bg-bg-surface border border-border-subtle">
          <h3 className="font-['Space_Grotesk'] font-bold mb-3">Face heatmaps</h3>
          <HeatmapViewer analysisId={analysis.id} heatmaps={analysis.heatmaps} isPhoto />
        </div>
      )}
      {isPhoto && <PhotoMetrics key={analysis.id} analysisId={analysis.id} videoId={analysis.videoId} artifacts={analysis.artifacts} heatmapCount={analysis.heatmaps.length} />}

      {/* Artifacts */}
      {!isPhoto && <div className="mb-4">
        <h3 className="font-['Space_Grotesk'] font-bold text-sm text-text-muted uppercase tracking-wider mb-3">Artifact breakdown</h3>
        <div className="space-y-2">
          {analysis.artifacts.map((a) => <ArtifactRow key={a.type} a={a} />)}
        </div>
      </div>}

      <div className="flex gap-3 flex-wrap pt-2">
        {!isPhoto && <Link
          to={`/individual/reports/${analysis.videoId}/frames`}
          className="inline-flex items-center gap-2 px-4 py-2 bg-bg-surface border border-border-subtle text-xs font-medium text-text-primary rounded-xl hover:border-text-muted transition-colors"
        >
          Frame-by-frame <ChevronRight size={13} />
        </Link>}
        <button
          onClick={() => download(analysis.id)}
          disabled={downloading}
          className="inline-flex items-center gap-2 px-4 py-2 bg-bg-surface border border-border-subtle text-xs font-medium text-text-primary rounded-xl hover:border-text-muted transition-colors disabled:opacity-50"
        >
          {downloading ? <LoaderCircle size={13} className="animate-spin" /> : <Download size={13} />}
          {downloading ? 'Downloading…' : 'Download PDF report'}
        </button>
        {downloadError && <span role="alert" className="self-center text-xs text-accent-alert">{downloadError}</span>}
        <span role="status" className="self-center text-xs text-accent-trust">{status === 'done' ? 'Report downloaded' : ''}</span>
      </div>
    </div>
  );
}

export default function IndividualReports() {
  const { id } = useParams();
  const navigate = useNavigate();
  const fetchReports = useCallback(async () =>
    (await videosApi.list()).filter((video) => video.analysisStatus === 'COMPLETED'), []);
  const { data: videos, loading, error, reload } = useApiQuery(fetchReports);
  const selectedId = id ?? videos?.[0]?.id;
  const [detail, setDetail] = useState<{
    id: string; analysis: AnalysisResponse | null; media: VideoResponse | null; error?: string;
  } | null>(null);

  useEffect(() => {
    if (!selectedId) return;
    let active = true;
    Promise.all([videosApi.getAnalysis(selectedId), videosApi.getById(selectedId)])
      .then(([analysis, media]) => {
        if (active) setDetail({ id: selectedId, analysis, media });
      })
      .catch((err: unknown) => {
        if (active) setDetail({ id: selectedId, analysis: null, media: null, error: getErrorMessage(err) });
      });
    return () => { active = false; };
  }, [selectedId]);

  const current = detail?.id === selectedId ? detail : null;
  const analysis = current?.analysis;
  const analysisLoading = !!selectedId && !current;

  const selectVideo = (vid: string) => {
    navigate(`/individual/reports/${vid}`, { replace: true });
  };

  return (
    <div className="max-w-5xl mx-auto px-6 py-10">
      <div className="mb-8">
        <h1 className="font-['Space_Grotesk'] text-3xl font-bold mb-1">Reports</h1>
        <p className="text-text-muted text-sm">Your completed analysis results.</p>
      </div>

      {loading ? (
        <div className="space-y-3">{[...Array(3)].map((_, i) => <div key={i} className="h-14 bg-bg-surface rounded-xl animate-pulse" />)}</div>
      ) : error ? (
        <div role="alert" className="p-8 rounded-xl bg-bg-surface text-center text-sm text-accent-alert">
          <p>{error}</p>
          <button onClick={reload} className="mt-3 underline">Retry</button>
        </div>
      ) : !videos?.length ? (
        <div className="text-center py-24">
          <FileText size={40} className="text-text-muted mx-auto mb-4" />
          <h2 className="font-['Space_Grotesk'] text-xl font-bold mb-2">No reports yet</h2>
          <p className="text-text-muted text-sm mb-6">Run your first analysis to see results here.</p>
          <button onClick={() => navigate('/individual/analysis')} className="px-5 py-2.5 bg-accent-trust text-bg-base text-sm font-semibold rounded-xl hover:opacity-90 transition-opacity">
            Start analysis
          </button>
        </div>
      ) : (
        <div className="grid lg:grid-cols-3 gap-6">
          {/* Report list */}
          <div className="space-y-2">
            <p className="text-xs font-semibold uppercase tracking-wider text-text-muted mb-3">Past analyses</p>
            {videos.map((v) => {
              const active = v.id === selectedId;
              const Icon = v.mediaType === 'IMAGE' ? Image : Video;
              return (
                <button
                  key={v.id}
                  onClick={() => selectVideo(v.id)}
                  className={`w-full text-left p-4 rounded-xl border transition-colors ${active ? 'border-accent-trust bg-accent-trust/5' : 'border-border-subtle bg-bg-surface hover:bg-bg-surface-alt hover:border-text-muted'}`}
                >
                  <div className="flex items-start gap-2">
                    <Icon size={14} className={active ? 'text-accent-trust mt-0.5' : 'text-text-muted mt-0.5'} />
                    <div>
                      <p className="text-sm font-medium text-text-primary truncate max-w-[160px]">{v.originalFileName}</p>
                      <div className="flex items-center gap-1.5 mt-1">
                        <Clock size={11} className="text-text-muted" />
                        <span className="text-xs text-text-muted">{new Date(v.uploadTime).toLocaleDateString()}</span>
                      </div>
                    </div>
                  </div>
                </button>
              );
            })}
          </div>

          {/* Report detail */}
          <div className="lg:col-span-2">
            {analysisLoading ? (
              <div className="space-y-4">
                <div className="h-48 bg-bg-surface rounded-2xl animate-pulse" />
                <div className="h-24 bg-bg-surface rounded-xl animate-pulse" />
              </div>
            ) : analysis ? (
              <motion.div key={analysis.id} initial={{ opacity: 0 }} animate={{ opacity: 1 }} transition={{ duration: 0.25 }}>
                <ReportDetail key={analysis.id} analysis={analysis} isPhoto={current?.media?.mediaType === 'IMAGE'} />
              </motion.div>
            ) : selectedId ? (
              <div className="p-8 rounded-2xl bg-bg-surface border border-border-subtle text-center">
                <p role={current?.error ? 'alert' : undefined} className="text-text-muted text-sm">{current?.error ?? 'No analysis data available for this file yet.'}</p>
              </div>
            ) : null}
          </div>
        </div>
      )}
    </div>
  );
}

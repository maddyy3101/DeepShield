import { useCallback, useState } from 'react';
import { useParams, Link } from 'react-router-dom';
import { ArrowLeft, AlertTriangle, RotateCcw } from 'lucide-react';
import { videosApi } from '../../api/client';
import { useApiQuery } from '../../hooks/useApiQuery';

const MOCK_FRAMES = Array.from({ length: 24 }, (_, i) => ({
  n: (i + 1) * 12,
  suspicious: [4, 9, 16, 20].includes(i),
  confidence: [4, 9, 16, 20].includes(i) ? 0.7 + Math.random() * 0.25 : 0.05 + Math.random() * 0.2,
  img: `https://images.unsplash.com/photo-${['1620712943543-bcc4688e7485', '1677442136019-21780ecad995', '1580927752452-89d86da3fa0a', '1518770660439-4636190af475'][i % 4]}?w=200&h=113&fit=crop&auto=format`,
}));

export default function FrameAnalysis() {
  const { id } = useParams();
  const fetchAnalysis = useCallback(() => {
    if (!id) return Promise.reject(new Error('Missing analysis ID'));
    return videosApi.getAnalysis(id);
  }, [id]);

  const { data: analysis, loading, error, reload } = useApiQuery(fetchAnalysis);
  const [selected, setSelected] = useState(0);
  const [viewMode, setViewMode] = useState<'original' | 'heatmap' | 'split'>('original');

  const frame = MOCK_FRAMES[selected];

  return (
    <div className="max-w-7xl mx-auto px-6 py-10">
      <div className="flex items-center gap-3 mb-6">
        <Link to={`/app/cases/${id}`} className="flex items-center gap-1.5 text-sm text-text-muted hover:text-text-primary transition-colors">
          <ArrowLeft size={15} /> Back to report
        </Link>
        <span className="text-border-subtle">/</span>
        <span className="text-sm text-text-primary">Frame-by-frame analysis</span>
      </div>

      <h1 className="font-['Space_Grotesk'] text-2xl font-bold mb-2">Frame-by-frame analysis</h1>
      <p className="text-sm text-text-muted mb-8">
        {loading ? 'Loading…' : `${analysis?.heatmaps.length ?? 0} suspicious frames flagged · ${MOCK_FRAMES.length} frames analyzed`}
      </p>

      {error ? (
        <div className="p-8 rounded-xl bg-bg-surface border border-accent-alert/30 text-center max-w-md mx-auto my-10">
          <AlertTriangle size={32} className="text-accent-alert mx-auto mb-3" />
          <p className="text-sm text-text-primary mb-4">{error}</p>
          <button
            onClick={reload}
            className="inline-flex items-center gap-2 px-4 py-2 bg-accent-alert text-white text-xs font-semibold rounded-lg hover:bg-red-600 transition-colors"
          >
            <RotateCcw size={14} /> Retry
          </button>
        </div>
      ) : (
        <div className="grid lg:grid-cols-3 gap-6">
        {/* Main viewer */}
        <div className="lg:col-span-2">
          <div className="flex gap-2 mb-3">
            {(['original', 'heatmap', 'split'] as const).map((m) => (
              <button
                key={m}
                onClick={() => setViewMode(m)}
                className={`text-xs px-3 py-1.5 rounded-lg font-medium transition-colors ${viewMode === m ? 'bg-accent-alert text-white' : 'bg-bg-surface border border-border-subtle text-text-muted hover:text-text-primary'}`}
              >
                {m.charAt(0).toUpperCase() + m.slice(1)}
              </button>
            ))}
          </div>
          <div className="relative rounded-2xl overflow-hidden aspect-video bg-bg-surface-alt">
            <img
              src={frame.img.replace('w=200&h=113', 'w=800&h=450')}
              alt={`Frame ${frame.n}`}
              className="w-full h-full object-cover"
            />
            {viewMode === 'heatmap' && (
              <div className="absolute inset-0 bg-gradient-to-br from-accent-alert/50 via-accent-warn/30 to-transparent mix-blend-screen" />
            )}
            {viewMode === 'split' && (
              <div className="absolute top-0 right-0 bottom-0 w-1/2 bg-gradient-to-r from-accent-alert/30 to-transparent" />
            )}
            <div className="absolute bottom-0 left-0 right-0 p-4 bg-gradient-to-t from-bg-base to-transparent">
              <div className="flex items-center justify-between">
                <span className="text-xs font-medium">Frame #{frame.n}</span>
                {frame.suspicious && (
                  <span className="text-xs text-accent-alert font-bold bg-accent-alert/10 px-2 py-0.5 rounded">
                    ⚠ SUSPICIOUS — {Math.round(frame.confidence * 100)}%
                  </span>
                )}
              </div>
            </div>
          </div>

          {/* Filmstrip */}
          <div className="mt-4 relative">
            <div className="flex gap-1.5 overflow-x-auto pb-2">
              {MOCK_FRAMES.map((f, i) => (
                <button
                  key={i}
                  onClick={() => setSelected(i)}
                  className={`relative flex-shrink-0 rounded-lg overflow-hidden border-2 transition-colors ${i === selected ? 'border-accent-alert' : f.suspicious ? 'border-accent-warn/60 hover:border-accent-warn' : 'border-transparent hover:border-border-subtle'}`}
                  style={{ width: 64, height: 36 }}
                >
                  <img src={f.img} alt={`Frame ${f.n}`} className="w-full h-full object-cover" />
                  {f.suspicious && (
                    <div className="absolute bottom-0 left-0 right-0 h-1 bg-accent-alert/70" />
                  )}
                </button>
              ))}
            </div>
            <div className="absolute bottom-2 left-0 right-0 flex gap-0.5 pointer-events-none">
              {MOCK_FRAMES.map((f, i) => (
                <div
                  key={i}
                  className="flex-1 h-0.5 rounded-full"
                  style={{ backgroundColor: i === selected ? '#E11D2E' : f.suspicious ? '#F5A623' : 'transparent' }}
                />
              ))}
            </div>
          </div>
        </div>

        {/* Side panel */}
        <div className="space-y-4">
          <div className={`p-5 rounded-xl border ${frame.suspicious ? 'border-accent-alert/30 bg-accent-alert/5' : 'border-border-subtle bg-bg-surface'}`}>
            <h3 className="font-['Space_Grotesk'] font-bold text-base mb-3">Frame #{frame.n}</h3>
            <div className="space-y-3">
              <div>
                <div className="flex justify-between text-xs mb-1">
                  <span className="text-text-muted">Manipulation score</span>
                  <span className={`font-bold ${frame.suspicious ? 'text-accent-alert' : 'text-accent-trust'}`}>{Math.round(frame.confidence * 100)}%</span>
                </div>
                <div className="h-1.5 bg-bg-surface-alt rounded-full overflow-hidden">
                  <div
                    className="h-full rounded-full transition-all duration-500"
                    style={{ width: `${Math.round(frame.confidence * 100)}%`, backgroundColor: frame.suspicious ? '#E11D2E' : '#22D3EE' }}
                  />
                </div>
              </div>
              {(['Lighting', 'Blending', 'DCT', 'Eye texture'] as const).map((label) => {
                const val = frame.suspicious ? Math.round((0.4 + Math.random() * 0.5) * 100) : Math.round(Math.random() * 20);
                return (
                  <div key={label}>
                    <div className="flex justify-between text-xs mb-1">
                      <span className="text-text-muted">{label}</span>
                      <span className="text-text-primary">{val}%</span>
                    </div>
                    <div className="h-1 bg-bg-surface-alt rounded-full overflow-hidden">
                      <div className="h-full rounded-full bg-border-subtle" style={{ width: `${val}%`, opacity: 0.6 + val / 200 }} />
                    </div>
                  </div>
                );
              })}
            </div>
          </div>

          <div className="p-4 rounded-xl bg-bg-surface border border-border-subtle">
            <p className="text-xs text-text-muted mb-2 font-medium">Suspicious frames</p>
            <div className="space-y-1.5">
              {MOCK_FRAMES.filter((f) => f.suspicious).map((f, i) => (
                <button
                  key={i}
                  onClick={() => setSelected(MOCK_FRAMES.findIndex((ff) => ff.n === f.n))}
                  className="w-full flex items-center justify-between text-xs p-2 rounded-lg hover:bg-bg-surface-alt transition-colors"
                >
                  <span className="text-text-muted">Frame #{f.n}</span>
                  <span className="text-accent-alert font-bold">{Math.round(f.confidence * 100)}%</span>
                </button>
              ))}
            </div>
          </div>
        </div>
      </div>
      )}
    </div>
  );
}

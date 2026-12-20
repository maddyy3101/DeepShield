import { VerdictBadge } from '../../components/VerdictBadge';
import { MediaFilename } from '../../components/MediaFilename';
import { useCallback, useState } from 'react';
import { Link } from 'react-router-dom';
import { AlertTriangle, RotateCcw } from 'lucide-react';
import { adminApi } from '../../api/client';
import { useApiQuery } from '../../hooks/useApiQuery';

export default function AdminCases() {
  const fetchVideos = useCallback(() => adminApi.getAllVideos(), []);
  const { data: videosData, loading, error, reload } = useApiQuery(fetchVideos);
  const videos = videosData ?? [];
  const [filter, setFilter] = useState('ALL');

  const [mediaFilter, setMediaFilter] = useState('ALL');
  const filtered = videos.filter((video) =>
    (filter === 'ALL' || video.analysisStatus === filter) &&
    (mediaFilter === 'ALL' || (video.mediaType ?? 'VIDEO') === mediaFilter)
  );

  return (
    <div className="max-w-7xl mx-auto px-6 py-10">
      <div className="mb-8">
        <h1 className="font-['Space_Grotesk'] text-3xl font-bold mb-1">All cases</h1>
        <p className="text-text-muted text-sm">Platform-wide evidence submissions.</p>
      </div>

      <div className="flex gap-2 mb-5 flex-wrap">
        {['ALL', 'PENDING', 'PROCESSING', 'COMPLETED', 'FAILED'].map((f) => (
          <button
            key={f}
            data-glow="warn"
            onClick={() => setFilter(f)}
            className={`text-xs px-3 py-1 rounded-lg transition-colors ${filter === f ? 'bg-accent-warn text-bg-base' : 'bg-bg-surface border border-border-subtle text-text-muted hover:text-text-primary'}`}
          >
            {f}
          </button>
        ))}
      </div>

      <div className="flex gap-2 mb-5 flex-wrap" role="group" aria-label="Media type">
        {([['ALL', 'All'], ['VIDEO', 'Video'], ['IMAGE', 'Photo']] as const).map(([value, label]) => (
          <button
            key={value}
            data-glow="warn"
            aria-pressed={mediaFilter === value}
            onClick={() => setMediaFilter(value)}
            className={`text-xs px-3 py-1 rounded-lg transition-colors ${mediaFilter === value ? 'bg-accent-warn text-bg-base' : 'bg-bg-surface border border-border-subtle text-text-muted hover:text-text-primary'}`}
          >
            {label}
          </button>
        ))}
      </div>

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
        <div className="rounded-xl border border-border-subtle overflow-hidden">
        <table className="w-full">
          <thead>
            <tr className="border-b border-border-subtle bg-bg-surface-alt">
              {['Filename', 'Date', 'Status', 'Verdict', ''].map((h) => (
                <th key={h} className="px-5 py-3 text-left text-xs font-medium text-text-muted">{h}</th>
              ))}
            </tr>
          </thead>
          <tbody>
            {loading
              ? [...Array(4)].map((_, i) => (
                  <tr key={i} className="border-b border-border-subtle">
                    {[...Array(5)].map((_, j) => <td key={j} className="px-5 py-4"><div className="h-3 bg-bg-surface-alt rounded animate-pulse" /></td>)}
                  </tr>
                ))
              : filtered.map((v) => (
                    <tr key={v.id} className="border-b border-border-subtle last:border-0 bg-bg-surface hover:bg-bg-surface-alt transition-colors">
                      <td className="px-5 py-3.5 text-sm font-medium text-text-primary max-w-[180px]"><MediaFilename media={v} /></td>
                      <td className="px-5 py-3.5 text-sm text-text-muted whitespace-nowrap">{new Date(v.uploadTime).toLocaleDateString()}</td>
                      <td className="px-5 py-3.5">
                        <span className={`text-xs font-medium px-2 py-0.5 rounded ${v.analysisStatus === 'COMPLETED' ? 'text-accent-trust bg-accent-trust/10' : v.analysisStatus === 'PROCESSING' ? 'text-accent-warn bg-accent-warn/10' : 'text-text-muted bg-bg-surface-alt'}`}>
                          {v.analysisStatus}
                        </span>
                      </td>
                      <td className="px-5 py-3.5">
                        <VerdictBadge videoId={v.id} status={v.analysisStatus} />
                      </td>
                      <td className="px-5 py-3.5 text-right">
                        {v.analysisStatus === 'COMPLETED' && (
                          <Link to={`/app/cases/${v.id}`} className="text-xs text-accent-trust hover:underline">View →</Link>
                        )}
                      </td>
                    </tr>
                ))
            }
            {!loading && !filtered.length && (
              <tr><td colSpan={5} className="p-8 text-center text-sm text-text-muted">No cases match these filters.</td></tr>
            )}
          </tbody>
        </table>
      </div>
      )}
    </div>
  );
}

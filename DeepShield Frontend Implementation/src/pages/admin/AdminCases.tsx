import { useCallback, useState } from 'react';
import { Link } from 'react-router-dom';
import { AlertTriangle, RotateCcw } from 'lucide-react';
import { adminApi } from '../../api/client';
import { useApiQuery } from '../../hooks/useApiQuery';

const UPLOADED_BY: Record<string, string> = {
  v1: 'Alex Morgan', v2: 'Sarah Chen', v3: 'Priya Sharma',
  v4: 'Alex Morgan', v5: 'Sarah Chen', v6: 'James O\'Brien',
};

const VERDICTS: Record<string, { p: string; c: number }> = {
  v1: { p: 'FAKE', c: 94.7 }, v2: { p: 'REAL', c: 88.2 },
  v4: { p: 'FAKE', c: 73.1 }, v6: { p: 'REAL', c: 94.3 },
};

export default function AdminCases() {
  const fetchVideos = useCallback(() => adminApi.getAllVideos(), []);
  const { data: videosData, loading, error, reload } = useApiQuery(fetchVideos);
  const videos = videosData ?? [];
  const [filter, setFilter] = useState('ALL');

  const filtered = filter === 'ALL' ? videos : videos.filter((v) => v.analysisStatus === filter);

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
            onClick={() => setFilter(f)}
            className={`text-xs px-3 py-1 rounded-lg transition-colors ${filter === f ? 'bg-accent-alert text-white' : 'bg-bg-surface border border-border-subtle text-text-muted hover:text-text-primary'}`}
          >
            {f}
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
              {['Filename', 'Uploaded by', 'Date', 'Status', 'Verdict', ''].map((h) => (
                <th key={h} className="px-5 py-3 text-left text-xs font-medium text-text-muted">{h}</th>
              ))}
            </tr>
          </thead>
          <tbody>
            {loading
              ? [...Array(4)].map((_, i) => (
                  <tr key={i} className="border-b border-border-subtle">
                    {[...Array(6)].map((_, j) => <td key={j} className="px-5 py-4"><div className="h-3 bg-bg-surface-alt rounded animate-pulse" /></td>)}
                  </tr>
                ))
              : filtered.map((v) => {
                  const verdict = VERDICTS[v.id];
                  return (
                    <tr key={v.id} className="border-b border-border-subtle last:border-0 bg-bg-surface hover:bg-bg-surface-alt transition-colors">
                      <td className="px-5 py-3.5 text-sm font-medium text-text-primary max-w-[180px]"><span className="truncate block">{v.originalFileName}</span></td>
                      <td className="px-5 py-3.5 text-sm text-text-muted">{UPLOADED_BY[v.id] ?? '—'}</td>
                      <td className="px-5 py-3.5 text-sm text-text-muted whitespace-nowrap">{new Date(v.uploadTime).toLocaleDateString()}</td>
                      <td className="px-5 py-3.5">
                        <span className={`text-xs font-medium px-2 py-0.5 rounded ${v.analysisStatus === 'COMPLETED' ? 'text-accent-trust bg-accent-trust/10' : v.analysisStatus === 'PROCESSING' ? 'text-accent-warn bg-accent-warn/10' : 'text-text-muted bg-bg-surface-alt'}`}>
                          {v.analysisStatus}
                        </span>
                      </td>
                      <td className="px-5 py-3.5">
                        {verdict
                          ? <span className={`text-xs font-bold px-2 py-0.5 rounded ${verdict.p === 'FAKE' ? 'text-accent-alert bg-accent-alert/10' : 'text-accent-trust bg-accent-trust/10'}`}>{verdict.p} {verdict.c}%</span>
                          : <span className="text-xs text-text-muted">—</span>}
                      </td>
                      <td className="px-5 py-3.5 text-right">
                        {v.analysisStatus === 'COMPLETED' && (
                          <Link to={`/app/cases/${v.id}`} className="text-xs text-accent-trust hover:underline">View →</Link>
                        )}
                      </td>
                    </tr>
                  );
                })
            }
          </tbody>
        </table>
      </div>
      )}
    </div>
  );
}

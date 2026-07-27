import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Filter } from 'lucide-react';
import { videosApi } from '../../api/client';
import type { VideoResponse } from '../../types/api';

function StatusBadge({ s }: { s: VideoResponse['analysisStatus'] }) {
  const map = { PENDING: 'text-text-muted bg-bg-surface-alt', PROCESSING: 'text-accent-warn bg-accent-warn/10', COMPLETED: 'text-accent-trust bg-accent-trust/10', FAILED: 'text-accent-alert bg-accent-alert/10' };
  return <span className={`text-xs font-medium px-2 py-0.5 rounded ${map[s]}`}>{s}</span>;
}

function VerdictBadge({ videoId }: { videoId: string }) {
  const verdictMap: Record<string, { p: string; c: number }> = {
    v1: { p: 'FAKE', c: 94.7 }, v2: { p: 'REAL', c: 88.2 }, v4: { p: 'FAKE', c: 73.1 }, v6: { p: 'REAL', c: 94.3 }
  };
  const v = verdictMap[videoId];
  if (!v) return <span className="text-xs text-text-muted">—</span>;
  return (
    <span className={`text-xs font-bold px-2 py-0.5 rounded ${v.p === 'FAKE' ? 'text-accent-alert bg-accent-alert/10' : 'text-accent-trust bg-accent-trust/10'}`}>
      {v.p} {v.c.toFixed(1)}%
    </span>
  );
}

export default function Cases() {
  const [videos, setVideos] = useState<VideoResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [statusFilter, setStatusFilter] = useState('ALL');

  useEffect(() => {
    videosApi.list().then((v) => { setVideos(v); setLoading(false); });
  }, []);

  const filtered = statusFilter === 'ALL' ? videos : videos.filter((v) => v.analysisStatus === statusFilter);

  return (
    <div className="max-w-7xl mx-auto px-6 py-10">
      <div className="flex items-center justify-between mb-8">
        <div>
          <h1 className="font-['Space_Grotesk'] text-3xl font-bold mb-1">My Cases</h1>
          <p className="text-text-muted text-sm">All evidence submissions and analysis results.</p>
        </div>
        <Link to="/app/new-analysis" className="px-4 py-2 bg-accent-alert text-white text-sm font-semibold rounded-xl hover:bg-red-600 transition-colors">+ New Analysis</Link>
      </div>

      <div className="flex items-center gap-2 mb-5">
        <Filter size={15} className="text-text-muted" />
        <span className="text-xs text-text-muted">Filter:</span>
        {['ALL', 'PENDING', 'PROCESSING', 'COMPLETED', 'FAILED'].map((f) => (
          <button
            key={f}
            onClick={() => setStatusFilter(f)}
            className={`text-xs px-3 py-1 rounded-lg transition-colors ${statusFilter === f ? 'bg-accent-alert text-white' : 'bg-bg-surface border border-border-subtle text-text-muted hover:text-text-primary'}`}
          >
            {f}
          </button>
        ))}
      </div>

      <div className="rounded-xl border border-border-subtle overflow-hidden">
        <table className="w-full">
          <thead>
            <tr className="border-b border-border-subtle bg-bg-surface-alt">
              {['Filename', 'Upload Date', 'Size', 'Status', 'Verdict', ''].map((h) => (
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
              : filtered.map((v) => (
                  <tr key={v.id} className="border-b border-border-subtle last:border-0 bg-bg-surface hover:bg-bg-surface-alt transition-colors">
                    <td className="px-5 py-3.5 text-sm font-medium text-text-primary max-w-[220px]">
                      <span className="truncate block">{v.originalFileName}</span>
                    </td>
                    <td className="px-5 py-3.5 text-sm text-text-muted whitespace-nowrap">{new Date(v.uploadTime).toLocaleDateString()}</td>
                    <td className="px-5 py-3.5 text-sm text-text-muted">{(v.fileSize / 1e6).toFixed(1)} MB</td>
                    <td className="px-5 py-3.5"><StatusBadge s={v.analysisStatus} /></td>
                    <td className="px-5 py-3.5"><VerdictBadge videoId={v.id} /></td>
                    <td className="px-5 py-3.5 text-right">
                      {v.analysisStatus === 'COMPLETED' && (
                        <Link to={`/app/cases/${v.id}`} className="text-xs text-accent-trust hover:underline">View →</Link>
                      )}
                    </td>
                  </tr>
                ))
            }
          </tbody>
        </table>
        {!loading && filtered.length === 0 && (
          <div className="py-16 text-center text-sm text-text-muted">No cases match this filter.</div>
        )}
      </div>
    </div>
  );
}

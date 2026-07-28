import { useCallback } from 'react';
import { Link } from 'react-router-dom';
import { PlusCircle, TrendingUp, Clock, CheckCircle2, AlertTriangle, RotateCcw } from 'lucide-react';
import { videosApi } from '../../api/client';
import { useAuthStore } from '../../store/authStore';
import { useApiQuery } from '../../hooks/useApiQuery';
import type { VideoResponse } from '../../types/api';

function StatusBadge({ status }: { status: VideoResponse['analysisStatus'] }) {
  const map = { PENDING: ['text-text-muted bg-bg-surface-alt', 'Pending'], PROCESSING: ['text-accent-warn bg-accent-warn/10', 'Processing'], COMPLETED: ['text-accent-trust bg-accent-trust/10', 'Completed'], FAILED: ['text-accent-alert bg-accent-alert/10', 'Failed'] };
  const [cls, label] = map[status] ?? ['text-text-muted', status];
  return <span className={`text-xs font-medium px-2 py-0.5 rounded ${cls}`}>{label}</span>;
}

function formatBytes(n: number) {
  if (n > 1e6) return (n / 1e6).toFixed(1) + ' MB';
  return (n / 1e3).toFixed(0) + ' KB';
}

export default function UserDashboard() {
  const { user } = useAuthStore();
  const fetchList = useCallback(() => videosApi.list(), []);
  const { data: videosData, loading, error, reload } = useApiQuery(fetchList);
  const videos = videosData ?? [];

  const total = videos.length;
  const completed = videos.filter((v) => v.analysisStatus === 'COMPLETED').length;
  const pending = videos.filter((v) => v.analysisStatus === 'PENDING' || v.analysisStatus === 'PROCESSING').length;

  return (
    <div className="max-w-7xl mx-auto px-6 py-10">
      <div className="mb-8">
        <h1 className="font-['Space_Grotesk'] text-3xl font-bold mb-1">
          Welcome back, {user?.name?.split(' ')[0] ?? 'Investigator'}
        </h1>
        <p className="text-text-muted text-sm">{user?.organization} · {user?.designation}</p>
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
        <>
          <div className="grid sm:grid-cols-3 gap-4 mb-10">
            {[
              { icon: TrendingUp, label: 'Total Cases', value: loading ? '—' : total, color: 'text-text-primary' },
              { icon: Clock, label: 'In Progress', value: loading ? '—' : pending, color: 'text-accent-warn' },
              { icon: CheckCircle2, label: 'Completed', value: loading ? '—' : completed, color: 'text-accent-trust' },
            ].map(({ icon: Icon, label, value, color }) => (
              <div key={label} className="p-6 rounded-xl bg-bg-surface border border-border-subtle">
                <div className="flex items-center gap-2 mb-3">
                  <Icon size={16} className="text-text-muted" />
                  <span className="text-xs text-text-muted">{label}</span>
                </div>
                <p className={`font-['Space_Grotesk'] text-3xl font-bold ${color}`}>{value}</p>
              </div>
            ))}
          </div>

          {user?.role !== 'INVESTIGATOR' && (
            <div className="mb-10">
              <div className="p-8 rounded-2xl bg-bg-surface border border-border-subtle border-dashed flex flex-col sm:flex-row items-center gap-6 justify-between">
                <div>
                  <h2 className="font-['Space_Grotesk'] text-xl font-bold mb-2">Run a new analysis</h2>
                  <p className="text-text-muted text-sm max-w-sm">Upload video or photo evidence for multi-branch deepfake analysis. Results typically available in under 30 seconds.</p>
                </div>
                <Link
                  to="/app/new-analysis"
                  className="flex-shrink-0 inline-flex items-center gap-2 px-6 py-3 bg-accent-alert text-white font-semibold rounded-xl hover:bg-red-600 transition-colors text-sm whitespace-nowrap"
                >
                  <PlusCircle size={17} /> New Analysis
                </Link>
              </div>
            </div>
          )}

          <div>
            <h2 className="font-['Space_Grotesk'] text-lg font-bold mb-4">Recent cases</h2>
            {loading ? (
              <div className="space-y-2">{[...Array(3)].map((_, i) => <div key={i} className="h-14 rounded-xl bg-bg-surface animate-pulse" />)}</div>
            ) : (
              <div className="rounded-xl border border-border-subtle overflow-hidden">
                <table className="w-full">
                  <thead>
                    <tr className="border-b border-border-subtle bg-bg-surface-alt">
                      {['File', 'Uploaded', 'Size', 'Status', ''].map((h) => (
                        <th key={h} className="px-5 py-3 text-left text-xs font-medium text-text-muted">{h}</th>
                      ))}
                    </tr>
                  </thead>
                  <tbody>
                    {videos.slice(0, 5).map((v) => (
                      <tr key={v.id} className="border-b border-border-subtle last:border-0 bg-bg-surface hover:bg-bg-surface-alt transition-colors">
                        <td className="px-5 py-3.5">
                          <div className="flex items-center gap-2">
                            {v.analysisStatus === 'PENDING' || v.analysisStatus === 'PROCESSING'
                              ? <Clock size={14} className="text-accent-warn" />
                              : <AlertTriangle size={14} className="text-text-muted" />}
                            <span className="text-sm font-medium text-text-primary truncate max-w-[200px]">{v.originalFileName}</span>
                          </div>
                        </td>
                        <td className="px-5 py-3.5 text-sm text-text-muted whitespace-nowrap">
                          {new Date(v.uploadTime).toLocaleDateString()}
                        </td>
                        <td className="px-5 py-3.5 text-sm text-text-muted">{formatBytes(v.fileSize)}</td>
                        <td className="px-5 py-3.5"><StatusBadge status={v.analysisStatus} /></td>
                        <td className="px-5 py-3.5 text-right">
                          {v.analysisStatus === 'COMPLETED' && (
                            <Link to={`/app/cases/${v.id}`} className="text-xs text-accent-trust hover:underline">View report →</Link>
                          )}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
            <div className="mt-4 text-right">
              <Link to="/app/cases" className="text-sm text-text-muted hover:text-text-primary transition-colors">View all cases →</Link>
            </div>
          </div>
        </>
      )}
    </div>
  );
}

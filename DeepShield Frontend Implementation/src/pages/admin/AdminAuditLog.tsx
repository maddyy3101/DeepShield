import { useCallback, useState } from 'react';
import { AlertTriangle, RotateCcw } from 'lucide-react';
import { adminApi } from '../../api/client';
import { useApiQuery } from '../../hooks/useApiQuery';

const ACTION_COLORS: Record<string, string> = {
  LOGIN: 'text-accent-trust bg-accent-trust/10',
  UPLOAD_VIDEO: 'text-accent-warn bg-accent-warn/10',
  RUN_ANALYSIS: 'text-text-muted bg-bg-surface-alt',
  VIEW_REPORT: 'text-text-muted bg-bg-surface-alt',
  DOWNLOAD_REPORT: 'text-accent-trust bg-accent-trust/10',
  USER_SUSPEND: 'text-accent-alert bg-accent-alert/10',
};

export default function AdminAuditLog() {
  const fetchAuditLog = useCallback(() => adminApi.getAuditLog(), []);
  const { data: logsData, loading, error, reload } = useApiQuery(fetchAuditLog);
  const logs = logsData ?? [];
  const [actionFilter, setActionFilter] = useState('ALL');

  const actions = ['ALL', ...Array.from(new Set(logs.map((l) => l.action)))];
  const filtered = actionFilter === 'ALL' ? logs : logs.filter((l) => l.action === actionFilter);

  return (
    <div className="max-w-7xl mx-auto px-6 py-10">
      <div className="mb-8">
        <h1 className="font-['Space_Grotesk'] text-3xl font-bold mb-1">Audit log</h1>
        <p className="text-text-muted text-sm">Every platform event, timestamped and attributed.</p>
      </div>

      <div className="flex gap-2 mb-5 flex-wrap">
        {actions.map((a) => (
          <button
            key={a}
            data-glow="warn"
            onClick={() => setActionFilter(a)}
            className={`text-xs px-3 py-1 rounded-lg transition-colors ${actionFilter === a ? 'bg-accent-warn text-bg-base' : 'bg-bg-surface border border-border-subtle text-text-muted hover:text-text-primary'}`}
          >
            {a}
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
                {['Timestamp', 'User', 'Action', 'IP', 'User Agent'].map((h) => (
                  <th key={h} className="px-5 py-3 text-left text-xs font-medium text-text-muted">{h}</th>
                ))}
              </tr>
            </thead>
            <tbody>
              {loading
                ? [...Array(5)].map((_, i) => (
                    <tr key={i} className="border-b border-border-subtle">
                      {[...Array(5)].map((_, j) => <td key={j} className="px-5 py-4"><div className="h-3 bg-bg-surface-alt rounded animate-pulse" /></td>)}
                    </tr>
                  ))
                : filtered.map((l) => (
                    <tr key={l.id} className="border-b border-border-subtle last:border-0 bg-bg-surface hover:bg-bg-surface-alt transition-colors">
                      <td className="px-5 py-3.5 text-xs text-text-muted font-mono whitespace-nowrap">
                        {new Date(l.timestamp).toLocaleString()}
                      </td>
                      <td className="px-5 py-3.5 text-sm text-text-primary">{l.userName}</td>
                      <td className="px-5 py-3.5">
                        <span className={`text-xs font-bold px-2 py-0.5 rounded ${ACTION_COLORS[l.action] ?? 'text-text-muted bg-bg-surface-alt'}`}>
                          {l.action}
                        </span>
                      </td>
                      <td className="px-5 py-3.5 text-xs text-text-muted font-mono">{l.ip}</td>
                      <td className="px-5 py-3.5 text-xs text-text-muted max-w-[200px] truncate">{l.userAgent}</td>
                    </tr>
                  ))
              }
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}

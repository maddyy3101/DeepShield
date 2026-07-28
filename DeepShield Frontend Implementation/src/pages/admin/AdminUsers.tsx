import { useCallback, useState } from 'react';
import { AlertTriangle, RotateCcw } from 'lucide-react';
import { adminApi } from '../../api/client';
import { useApiQuery } from '../../hooks/useApiQuery';

function RoleBadge({ role }: { role: string }) {
  const map: Record<string, string> = { ADMIN: 'text-accent-warn bg-accent-warn/10', INVESTIGATOR: 'text-accent-alert bg-accent-alert/10', ANALYST: 'text-accent-trust bg-accent-trust/10' };
  return <span className={`text-xs font-bold px-2 py-0.5 rounded ${map[role] ?? 'text-text-muted bg-bg-surface-alt'}`}>{role}</span>;
}

export default function AdminUsers() {
  const fetchUsers = useCallback(() => adminApi.getUsers(), []);
  const { data: usersData, loading, error, reload } = useApiQuery(fetchUsers);
  const users = usersData ?? [];
  const [search, setSearch] = useState('');

  const filtered = users.filter((u) =>
    [u.name, u.email, u.role, u.organization].some((f) => f?.toLowerCase().includes(search.toLowerCase()))
  );

  return (
    <div className="max-w-7xl mx-auto px-6 py-10">
      <div className="flex items-center justify-between mb-8">
        <div>
          <h1 className="font-['Space_Grotesk'] text-3xl font-bold mb-1">User management</h1>
          <p className="text-text-muted text-sm">{users.length} registered users · read-only</p>
        </div>
        <input
          value={search}
          onChange={(e) => setSearch(e.target.value)}
          placeholder="Search users…"
          className="bg-bg-surface border border-border-subtle rounded-lg px-4 py-2 text-sm text-text-primary placeholder-text-muted focus:outline-none focus:border-accent-trust transition-colors w-56"
        />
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
                {['Name', 'Email', 'Role', 'Organization', 'Status', 'Joined'].map((h) => (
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
                : filtered.map((u) => (
                  <tr key={u.id} className="border-b border-border-subtle last:border-0 bg-bg-surface hover:bg-bg-surface-alt transition-colors">
                    <td className="px-5 py-3.5">
                      <div className="flex items-center gap-3">
                        <div className="w-8 h-8 rounded-full bg-bg-surface-alt border border-border-subtle flex items-center justify-center text-xs font-bold text-text-muted flex-shrink-0">
                          {u.name.charAt(0)}
                        </div>
                        <span className="text-sm font-medium text-text-primary">{u.name}</span>
                      </div>
                    </td>
                    <td className="px-5 py-3.5 text-sm text-text-muted">{u.email}</td>
                    <td className="px-5 py-3.5"><RoleBadge role={u.role} /></td>
                    <td className="px-5 py-3.5 text-sm text-text-muted">{u.organization ?? '—'}</td>
                    <td className="px-5 py-3.5">
                      <span className={`text-xs font-medium px-2 py-0.5 rounded ${u.status === 'ACTIVE' ? 'text-accent-trust bg-accent-trust/10' : 'text-accent-alert bg-accent-alert/10'}`}>
                        {u.status}
                      </span>
                    </td>
                    <td className="px-5 py-3.5 text-sm text-text-muted">{new Date(u.createdAt).toLocaleDateString()}</td>
                  </tr>
                ))
            }
          </tbody>
        </table>
        {!loading && filtered.length === 0 && (
          <div className="py-12 text-center text-sm text-text-muted">No users match "{search}"</div>
        )}
      </div>
      )}
    </div>
  );
}

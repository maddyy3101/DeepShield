import { useCallback } from 'react';
import { BarChart, Bar, LineChart, Line, XAxis, YAxis, CartesianGrid, Tooltip, ResponsiveContainer } from 'recharts';
import { TrendingUp, Eye, AlertTriangle, Clock, Activity, RotateCcw } from 'lucide-react';
import { adminApi } from '../../api/client';
import { useApiQuery } from '../../hooks/useApiQuery';

const CustomTooltip = ({ active, payload, label }: { active?: boolean; payload?: Array<{ value: number; color: string }>; label?: string }) => {
  if (active && payload?.length) {
    return (
      <div className="bg-bg-surface border border-border-subtle rounded-lg p-3 text-xs shadow-xl">
        <p className="text-text-muted mb-1">{label}</p>
        {payload.map((p, i) => (
          <p key={i} className="font-semibold" style={{ color: p.color }}>{p.value}</p>
        ))}
      </div>
    );
  }
  return null;
};

export default function AdminDashboard() {
  const fetchDashboard = useCallback(() => adminApi.getDashboard(), []);
  const { data, loading, error, reload } = useApiQuery(fetchDashboard);

  const monthlyData = data?.monthlyStatistics
    ? Object.entries(data.monthlyStatistics).map(([month, count]) => ({ month: month.replace(' 20', " '"), uploads: count }))
    : [];

  const artifactData = data?.artifactFrequency
    ? Object.entries(data.artifactFrequency).map(([name, count]) => ({ name: name.split(' ')[0], count }))
    : [];

  const stats = data
    ? [
        { icon: Activity, label: 'Total Videos', value: data.totalVideos, color: 'text-text-primary' },
        { icon: Eye, label: 'REAL', value: data.realVideos, color: 'text-accent-trust' },
        { icon: AlertTriangle, label: 'FAKE', value: data.fakeVideos, color: 'text-accent-alert' },
        { icon: Clock, label: 'Pending', value: data.pendingAnalysis, color: 'text-accent-warn' },
        { icon: TrendingUp, label: 'Avg Confidence', value: `${(data.averageConfidence * 100).toFixed(1)}%`, color: 'text-text-primary' },
      ]
    : [];

  return (
    <div className="max-w-7xl mx-auto px-6 py-10">
      <div className="mb-8">
        <h1 className="font-['Space_Grotesk'] text-3xl font-bold mb-1">Platform overview</h1>
        <p className="text-text-muted text-sm">Real-time forensics activity across all users.</p>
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
      ) : loading ? (
        <div className="grid sm:grid-cols-5 gap-4 mb-8">{[...Array(5)].map((_, i) => <div key={i} className="h-24 bg-bg-surface rounded-xl animate-pulse" />)}</div>
      ) : (
        <div className="grid sm:grid-cols-3 lg:grid-cols-5 gap-4 mb-8">
          {stats.map(({ icon: Icon, label, value, color }) => (
            <div key={label} className="p-5 rounded-xl bg-bg-surface border border-border-subtle">
              <div className="flex items-center gap-2 mb-2">
                <Icon size={14} className="text-text-muted" />
                <span className="text-xs text-text-muted">{label}</span>
              </div>
              <p className={`font-['Space_Grotesk'] text-2xl font-bold ${color}`}>{value}</p>
            </div>
          ))}
        </div>
      )}

      <div className="grid lg:grid-cols-2 gap-6">
        <div className="p-6 rounded-2xl bg-bg-surface border border-border-subtle">
          <h2 className="font-['Space_Grotesk'] font-bold text-base mb-5">Monthly upload trend</h2>
          {loading ? (
            <div className="h-48 bg-bg-surface-alt rounded-xl animate-pulse" />
          ) : (
            <ResponsiveContainer width="100%" height={200}>
              <LineChart data={monthlyData}>
                <CartesianGrid strokeDasharray="3 3" stroke="#242832" />
                <XAxis dataKey="month" tick={{ fill: '#9AA1AC', fontSize: 11 }} axisLine={false} tickLine={false} />
                <YAxis tick={{ fill: '#9AA1AC', fontSize: 11 }} axisLine={false} tickLine={false} />
                <Tooltip content={<CustomTooltip />} />
                <Line type="monotone" dataKey="uploads" stroke="#22D3EE" strokeWidth={2} dot={{ fill: '#22D3EE', r: 3 }} activeDot={{ r: 5 }} />
              </LineChart>
            </ResponsiveContainer>
          )}
        </div>

        <div className="p-6 rounded-2xl bg-bg-surface border border-border-subtle">
          <h2 className="font-['Space_Grotesk'] font-bold text-base mb-5">Artifact frequency</h2>
          {loading ? (
            <div className="h-48 bg-bg-surface-alt rounded-xl animate-pulse" />
          ) : (
            <ResponsiveContainer width="100%" height={200}>
              <BarChart data={artifactData}>
                <CartesianGrid strokeDasharray="3 3" stroke="#242832" />
                <XAxis dataKey="name" tick={{ fill: '#9AA1AC', fontSize: 10 }} axisLine={false} tickLine={false} />
                <YAxis tick={{ fill: '#9AA1AC', fontSize: 11 }} axisLine={false} tickLine={false} />
                <Tooltip content={<CustomTooltip />} />
                <Bar dataKey="count" fill="#E11D2E" radius={[4, 4, 0, 0]} opacity={0.85} />
              </BarChart>
            </ResponsiveContainer>
          )}
        </div>
      </div>

      {data && (
        <div className="mt-6">
          <h2 className="font-['Space_Grotesk'] font-bold text-base mb-4">Recent uploads</h2>
          <div className="rounded-xl border border-border-subtle overflow-hidden">
            <table className="w-full">
              <thead>
                <tr className="border-b border-border-subtle bg-bg-surface-alt">
                  {['File', 'Uploaded', 'Status'].map((h) => (
                    <th key={h} className="px-5 py-3 text-left text-xs font-medium text-text-muted">{h}</th>
                  ))}
                </tr>
              </thead>
              <tbody>
                {data.recentUploads.map((v) => (
                  <tr key={v.id} className="border-b border-border-subtle last:border-0 bg-bg-surface hover:bg-bg-surface-alt transition-colors">
                    <td className="px-5 py-3.5 text-sm text-text-primary">{v.originalFileName}</td>
                    <td className="px-5 py-3.5 text-sm text-text-muted">{new Date(v.uploadTime).toLocaleDateString()}</td>
                    <td className="px-5 py-3.5">
                      <span className={`text-xs font-medium px-2 py-0.5 rounded ${v.analysisStatus === 'COMPLETED' ? 'text-accent-trust bg-accent-trust/10' : v.analysisStatus === 'PROCESSING' ? 'text-accent-warn bg-accent-warn/10' : 'text-text-muted bg-bg-surface-alt'}`}>
                        {v.analysisStatus}
                      </span>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}
    </div>
  );
}

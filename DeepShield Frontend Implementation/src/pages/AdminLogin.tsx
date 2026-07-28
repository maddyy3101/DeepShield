import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { ScanFace, Eye, EyeOff, ShieldAlert, ArrowLeft } from 'lucide-react';
import { authApi } from '../api/client';
import { getErrorMessage } from '../api/errorMessage';
import { useAuthStore } from '../store/authStore';

export default function AdminLogin() {
  const [form, setForm] = useState({ email: '', password: '' });
  const [showPw, setShowPw] = useState(false);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const navigate = useNavigate();
  const { setAuth } = useAuthStore();

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    setLoading(true);
    try {
      const { token, user } = await authApi.login(form);
      if (user.role !== 'ADMIN') {
        setError('Access denied. This login is for platform administrators only.');
        setLoading(false);
        return;
      }
      setAuth(user, token, 'admin');
      navigate('/admin/dashboard');
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="min-h-screen bg-bg-base flex items-center justify-center px-4">
      <div className="w-full max-w-md">
        <div className="text-center mb-8">
          <Link to="/" className="inline-flex items-center gap-2 mb-6">
            <ScanFace size={28} className="text-accent-alert" />
            <span className="font-['Space_Grotesk'] font-bold text-xl text-text-primary">DeepShield</span>
          </Link>
          <div className="flex items-center justify-center gap-2 mb-3">
            <ShieldAlert size={18} className="text-accent-warn" />
            <span className="text-xs px-2 py-0.5 rounded-full bg-accent-warn/10 border border-accent-warn/20 text-accent-warn font-medium">
              Administrator access
            </span>
          </div>
          <h1 className="font-['Space_Grotesk'] text-2xl font-bold text-text-primary mb-1">Admin portal</h1>
          <p className="text-sm text-text-muted">Restricted to platform administrators.</p>
        </div>

        <div className="bg-bg-surface border border-border-subtle rounded-2xl p-8">
          {error && (
            <div className="mb-5 p-3 rounded-lg bg-red-950/40 border border-accent-alert/30 text-sm text-accent-alert">{error}</div>
          )}
          <form onSubmit={handleSubmit} className="space-y-5">
            <div>
              <label className="block text-xs font-medium text-text-muted mb-1.5">Administrator email</label>
              <input
                type="email" required value={form.email}
                onChange={(e) => setForm({ ...form, email: e.target.value })}
                placeholder="admin@deepshield.io"
                className="w-full bg-bg-surface-alt border border-border-subtle rounded-lg px-4 py-2.5 text-sm text-text-primary placeholder-text-muted focus:outline-none focus:border-accent-warn transition-colors"
              />
            </div>
            <div>
              <label className="block text-xs font-medium text-text-muted mb-1.5">Password</label>
              <div className="relative">
                <input
                  type={showPw ? 'text' : 'password'} required value={form.password}
                  onChange={(e) => setForm({ ...form, password: e.target.value })}
                  placeholder="••••••••"
                  className="w-full bg-bg-surface-alt border border-border-subtle rounded-lg px-4 py-2.5 pr-10 text-sm text-text-primary placeholder-text-muted focus:outline-none focus:border-accent-warn transition-colors"
                />
                <button type="button" onClick={() => setShowPw(!showPw)} className="absolute right-3 top-1/2 -translate-y-1/2 text-text-muted">
                  {showPw ? <EyeOff size={15} /> : <Eye size={15} />}
                </button>
              </div>
            </div>
            <button
              type="submit" disabled={loading}
              className="w-full py-3 bg-accent-warn text-bg-base font-semibold rounded-xl hover:opacity-90 transition-opacity disabled:opacity-60 text-sm"
            >
              {loading ? 'Authenticating…' : 'Sign in as administrator'}
            </button>
            <p className="text-xs text-text-muted text-center">
              Development admin: <code className="bg-bg-surface-alt px-1 rounded">admin@deepshield.io</code>
              {' · '}
              <code className="bg-bg-surface-alt px-1 rounded">Admin@123</code>
            </p>
          </form>
          <div className="mt-6 pt-5 border-t border-border-subtle text-center">
            <Link to="/get-started" className="inline-flex items-center gap-1.5 text-xs text-text-muted hover:text-text-primary transition-colors">
              <ArrowLeft size={13} /> Not an admin? Log in here
            </Link>
          </div>
        </div>
      </div>
    </div>
  );
}

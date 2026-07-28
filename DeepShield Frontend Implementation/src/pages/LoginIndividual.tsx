import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { ScanFace, Eye, EyeOff, ArrowLeft } from 'lucide-react';
import { authApi } from '../api/client';
import { useAuthStore } from '../store/authStore';

export default function LoginIndividual() {
  const [tab, setTab] = useState<'login' | 'register'>('login');
  const [showPw, setShowPw] = useState(false);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const navigate = useNavigate();
  const { setAuth } = useAuthStore();

  const [loginForm, setLoginForm] = useState({ email: '', password: '' });
  const [regForm, setRegForm] = useState({ name: '', email: '', password: '' });

  const handleLogin = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    setLoading(true);
    try {
      const { token, user } = await authApi.login(loginForm);
      setAuth(user, token, 'individual');
      navigate('/individual/home');
    } catch {
      setError('Invalid credentials. Try any email with the mock adapter.');
    } finally {
      setLoading(false);
    }
  };

  const handleRegister = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    setLoading(true);
    try {
      const { token, user } = await authApi.register({ ...regForm, role: 'ANALYST' });
      setAuth(user, token, 'individual');
      navigate('/individual/home');
    } catch {
      setError('Registration failed. Please try again.');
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
          <div className="flex items-center justify-center gap-2 mb-5">
            <Link to="/get-started" className="flex items-center gap-1.5 text-xs text-text-muted hover:text-text-primary transition-colors">
              <ArrowLeft size={13} /> Back
            </Link>
            <span className="text-xs px-2 py-0.5 rounded-full bg-accent-trust/10 border border-accent-trust/20 text-accent-trust">Individual account</span>
          </div>
          <div className="flex rounded-xl bg-bg-surface border border-border-subtle p-1 gap-1">
            {(['login', 'register'] as const).map((t) => (
              <button
                key={t}
                onClick={() => { setTab(t); setError(''); }}
                className={`flex-1 py-2 text-sm font-medium rounded-lg transition-colors ${tab === t ? 'bg-bg-surface-alt text-text-primary' : 'text-text-muted hover:text-text-primary'}`}
              >
                {t === 'login' ? 'Log in' : 'Create account'}
              </button>
            ))}
          </div>
        </div>

        <div className="bg-bg-surface border border-border-subtle rounded-2xl p-8">
          {error && (
            <div className="mb-5 p-3 rounded-lg bg-red-950/40 border border-accent-alert/30 text-sm text-accent-alert">{error}</div>
          )}

          {tab === 'login' ? (
            <form onSubmit={handleLogin} className="space-y-5">
              <div>
                <label className="block text-xs font-medium text-text-muted mb-1.5">Email address</label>
                <input
                  type="email" required value={loginForm.email}
                  onChange={(e) => setLoginForm({ ...loginForm, email: e.target.value })}
                  placeholder="you@example.com"
                  className="w-full bg-bg-surface-alt border border-border-subtle rounded-lg px-4 py-2.5 text-sm text-text-primary placeholder-text-muted focus:outline-none focus:border-accent-trust transition-colors"
                />
              </div>
              <div>
                <label className="block text-xs font-medium text-text-muted mb-1.5">Password</label>
                <div className="relative">
                  <input
                    type={showPw ? 'text' : 'password'} required value={loginForm.password}
                    onChange={(e) => setLoginForm({ ...loginForm, password: e.target.value })}
                    placeholder="••••••••"
                    className="w-full bg-bg-surface-alt border border-border-subtle rounded-lg px-4 py-2.5 pr-10 text-sm text-text-primary placeholder-text-muted focus:outline-none focus:border-accent-trust transition-colors"
                  />
                  <button type="button" onClick={() => setShowPw(!showPw)} className="absolute right-3 top-1/2 -translate-y-1/2 text-text-muted">
                    {showPw ? <EyeOff size={15} /> : <Eye size={15} />}
                  </button>
                </div>
                <div className="mt-2 text-right">
                  <Link to="/forgot-password" className="text-xs text-text-muted hover:text-accent-trust transition-colors">Forgot password?</Link>
                </div>
              </div>
              <button
                type="submit" disabled={loading}
                className="w-full py-3 bg-accent-trust text-bg-base font-semibold rounded-xl hover:opacity-90 transition-opacity disabled:opacity-60 text-sm"
              >
                {loading ? 'Signing in…' : 'Sign in'}
              </button>
              <p className="text-xs text-text-muted text-center">
                Mock: use any email to log in as an individual analyst.
              </p>
            </form>
          ) : (
            <form onSubmit={handleRegister} className="space-y-4">
              <div>
                <label className="block text-xs font-medium text-text-muted mb-1.5">Full name</label>
                <input
                  type="text" required value={regForm.name}
                  onChange={(e) => setRegForm({ ...regForm, name: e.target.value })}
                  placeholder="Alex Morgan"
                  className="w-full bg-bg-surface-alt border border-border-subtle rounded-lg px-4 py-2.5 text-sm text-text-primary placeholder-text-muted focus:outline-none focus:border-accent-trust transition-colors"
                />
              </div>
              <div>
                <label className="block text-xs font-medium text-text-muted mb-1.5">Email address</label>
                <input
                  type="email" required value={regForm.email}
                  onChange={(e) => setRegForm({ ...regForm, email: e.target.value })}
                  placeholder="you@example.com"
                  className="w-full bg-bg-surface-alt border border-border-subtle rounded-lg px-4 py-2.5 text-sm text-text-primary placeholder-text-muted focus:outline-none focus:border-accent-trust transition-colors"
                />
              </div>
              <div>
                <label className="block text-xs font-medium text-text-muted mb-1.5">Password</label>
                <div className="relative">
                  <input
                    type={showPw ? 'text' : 'password'} required value={regForm.password}
                    onChange={(e) => setRegForm({ ...regForm, password: e.target.value })}
                    placeholder="••••••••"
                    className="w-full bg-bg-surface-alt border border-border-subtle rounded-lg px-4 py-2.5 pr-10 text-sm text-text-primary placeholder-text-muted focus:outline-none focus:border-accent-trust transition-colors"
                  />
                  <button type="button" onClick={() => setShowPw(!showPw)} className="absolute right-3 top-1/2 -translate-y-1/2 text-text-muted">
                    {showPw ? <EyeOff size={15} /> : <Eye size={15} />}
                  </button>
                </div>
              </div>
              <button
                type="submit" disabled={loading}
                className="w-full py-3 bg-accent-trust text-bg-base font-semibold rounded-xl hover:opacity-90 transition-opacity disabled:opacity-60 text-sm"
              >
                {loading ? 'Creating account…' : 'Create account'}
              </button>
            </form>
          )}
        </div>
      </div>
    </div>
  );
}

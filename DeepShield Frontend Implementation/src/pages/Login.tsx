import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { ScanFace, Eye, EyeOff, ArrowLeft } from 'lucide-react';
import { authApi } from '../api/client';
import { getErrorMessage } from '../api/errorMessage';
import { AuthTabBar, AuthTabPanel } from '../components/AuthTabs';
import { useAuthStore } from '../store/authStore';

export default function Login() {
  const [tab, setTab] = useState<'login' | 'register'>('login');
  const [showPw, setShowPw] = useState(false);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const navigate = useNavigate();
  const { setAuth } = useAuthStore();

  const [loginForm, setLoginForm] = useState({ email: '', password: '' });
  const [regForm, setRegForm] = useState({ name: '', email: '', password: '', designation: '', organization: '', role: 'INVESTIGATOR' as 'INVESTIGATOR' });

  const handleLogin = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    setLoading(true);
    try {
      const { token, user } = await authApi.login(loginForm);
      setAuth(user, token, user.role === 'ADMIN' ? 'admin' : 'organization');
      navigate(user.role === 'ADMIN' ? '/admin/dashboard' : '/app/dashboard');
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setLoading(false);
    }
  };

  const handleRegister = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    if (regForm.password.length < 8 || regForm.password.length > 128) {
      setError('Password must be between 8 and 128 characters.');
      return;
    }
    setLoading(true);
    try {
      const { token, user } = await authApi.register(regForm);
      setAuth(user, token, 'organization');
      navigate('/app/dashboard');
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
          <div className="flex items-center justify-center gap-2 mb-5">
            <Link to="/get-started" className="flex items-center gap-1.5 text-xs text-text-muted hover:text-text-primary transition-colors">
              <ArrowLeft size={13} /> Back
            </Link>
            <span className="text-xs px-2 py-0.5 rounded-full bg-accent-alert/10 border border-accent-alert/20 text-accent-alert">Organisation login</span>
          </div>
          <AuthTabBar tab={tab} onChange={(t) => { setTab(t); setError(''); }} />
        </div>

        <div className="bg-bg-surface border border-border-subtle rounded-2xl p-8">
          <AuthTabPanel tab={tab}>
            {error && <div role="alert" className="mb-5 p-3 rounded-lg bg-red-950/40 border border-accent-alert/30 text-sm text-accent-alert">{error}</div>}

            {tab === 'login' ? (
              <form onSubmit={handleLogin} className="space-y-5">
                <div>
                  <label className="block text-xs font-medium text-text-muted mb-1.5">Email address</label>
                  <input
                    type="email" required value={loginForm.email}
                    onChange={(e) => setLoginForm({ ...loginForm, email: e.target.value })}
                    placeholder="alex@deepshield.io"
                    className="w-full bg-bg-surface-alt border border-border-subtle rounded-lg px-4 py-2.5 text-sm text-text-primary placeholder-text-muted focus:outline-none focus:border-accent-alert transition-colors"
                  />
                </div>
                <div>
                  <label className="block text-xs font-medium text-text-muted mb-1.5">Password</label>
                  <div className="relative">
                    <input
                      type={showPw ? 'text' : 'password'} required minLength={8} maxLength={128} value={loginForm.password}
                      onChange={(e) => setLoginForm({ ...loginForm, password: e.target.value })}
                      placeholder="••••••••"
                      className="w-full bg-bg-surface-alt border border-border-subtle rounded-lg px-4 py-2.5 pr-10 text-sm text-text-primary placeholder-text-muted focus:outline-none focus:border-accent-alert transition-colors"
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
                  className="w-full py-3 bg-accent-alert text-white font-semibold rounded-xl hover:bg-red-600 transition-colors disabled:opacity-60 text-sm"
                >
                  {loading ? 'Signing in…' : 'Sign in'}
                </button>
                <p className="text-xs text-text-muted text-center">
                  Administrators should use the dedicated <Link to="/admin/login" className="text-accent-warn hover:underline">admin login</Link>.
                </p>
              </form>
            ) : (
              <form onSubmit={handleRegister} className="space-y-4">
                {[
                  { field: 'name', label: 'Full name', placeholder: 'Alex Morgan', type: 'text' },
                  { field: 'email', label: 'Email', placeholder: 'alex@agency.gov', type: 'email' },
                  { field: 'designation', label: 'Designation', placeholder: 'Senior Investigator', type: 'text' },
                  { field: 'organization', label: 'Organization', placeholder: 'FBI Digital Forensics', type: 'text' },
                ].map(({ field, label, placeholder, type }) => (
                  <div key={field}>
                    <label className="block text-xs font-medium text-text-muted mb-1.5">{label}</label>
                    <input
                      type={type} placeholder={placeholder}
                      required={field === 'name' || field === 'email'}
                      value={(regForm as Record<string, string>)[field]}
                      onChange={(e) => setRegForm({ ...regForm, [field]: e.target.value })}
                      className="w-full bg-bg-surface-alt border border-border-subtle rounded-lg px-4 py-2.5 text-sm text-text-primary placeholder-text-muted focus:outline-none focus:border-accent-alert transition-colors"
                    />
                  </div>
                ))}
                <div>
                  <label className="block text-xs font-medium text-text-muted mb-1.5">Password</label>
                  <div className="relative">
                    <input
                      type={showPw ? 'text' : 'password'} required minLength={8} maxLength={128} value={regForm.password}
                      onChange={(e) => setRegForm({ ...regForm, password: e.target.value })}
                      placeholder="••••••••"
                      className="w-full bg-bg-surface-alt border border-border-subtle rounded-lg px-4 py-2.5 pr-10 text-sm text-text-primary placeholder-text-muted focus:outline-none focus:border-accent-alert transition-colors"
                    />
                    <button type="button" onClick={() => setShowPw(!showPw)} className="absolute right-3 top-1/2 -translate-y-1/2 text-text-muted">
                      {showPw ? <EyeOff size={15} /> : <Eye size={15} />}
                    </button>
                  </div>
                  <p className="mt-1.5 text-xs text-text-muted">Use 8–128 characters.</p>
                </div>
                <div>
                  <label className="block text-xs font-medium text-text-muted mb-1.5">Role</label>
                  <select
                    value={regForm.role}
                    onChange={() => undefined}
                    className="w-full bg-bg-surface-alt border border-border-subtle rounded-lg px-4 py-2.5 text-sm text-text-primary focus:outline-none focus:border-accent-alert transition-colors"
                  >
                    <option value="INVESTIGATOR">Investigator</option>
                  </select>
                </div>
                <button
                  type="submit" disabled={loading}
                  className="w-full py-3 bg-accent-alert text-white font-semibold rounded-xl hover:bg-red-600 transition-colors disabled:opacity-60 text-sm"
                >
                  {loading ? 'Creating account…' : 'Create account'}
                </button>
              </form>
            )}
          </AuthTabPanel>
        </div>
      </div>
    </div>
  );
}

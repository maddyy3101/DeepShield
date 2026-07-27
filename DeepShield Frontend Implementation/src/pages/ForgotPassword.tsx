import { useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { ScanFace, ArrowLeft, Mail, CheckCircle } from 'lucide-react';
import { authApi } from '../api/client';

type State = 'request' | 'sent' | 'reset';

export default function ForgotPassword() {
  const [searchParams] = useSearchParams();
  const token = searchParams.get('token');
  const [state, setState] = useState<State>(token ? 'reset' : 'request');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [confirm, setConfirm] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [done, setDone] = useState(false);

  const handleRequest = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    setLoading(true);
    try {
      await authApi.requestPasswordReset(email);
      setState('sent');
    } catch {
      setError('Something went wrong. Please try again.');
    } finally {
      setLoading(false);
    }
  };

  const handleReset = async (e: React.FormEvent) => {
    e.preventDefault();
    if (password !== confirm) { setError('Passwords do not match.'); return; }
    setError('');
    setLoading(true);
    try {
      await authApi.resetPassword(token!, password);
      setDone(true);
    } catch {
      setError('Reset link may be expired. Please request a new one.');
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
        </div>
        <div className="bg-bg-surface border border-border-subtle rounded-2xl p-8">
          {state === 'request' && (
            <>
              <h1 className="font-['Space_Grotesk'] text-2xl font-bold mb-2">Forgot password?</h1>
              <p className="text-sm text-text-muted mb-6">Enter your email and we'll send a reset link.</p>
              {error && <div className="mb-4 p-3 rounded-lg bg-red-950/40 border border-accent-alert/30 text-sm text-accent-alert">{error}</div>}
              <form onSubmit={handleRequest} className="space-y-4">
                <div>
                  <label className="block text-xs font-medium text-text-muted mb-1.5">Email address</label>
                  <input
                    type="email" required value={email}
                    onChange={(e) => setEmail(e.target.value)}
                    placeholder="alex@deepshield.io"
                    className="w-full bg-bg-surface-alt border border-border-subtle rounded-lg px-4 py-2.5 text-sm text-text-primary placeholder-text-muted focus:outline-none focus:border-accent-alert transition-colors"
                  />
                </div>
                <button type="submit" disabled={loading} className="w-full py-3 bg-accent-alert text-white font-semibold rounded-xl hover:bg-red-600 transition-colors disabled:opacity-60 text-sm">
                  {loading ? 'Sending…' : 'Send reset link'}
                </button>
              </form>
            </>
          )}
          {state === 'sent' && (
            <div className="text-center">
              <div className="w-14 h-14 rounded-full bg-bg-surface-alt border border-border-subtle flex items-center justify-center mx-auto mb-5">
                <Mail size={24} className="text-accent-trust" />
              </div>
              <h1 className="font-['Space_Grotesk'] text-2xl font-bold mb-2">Check your email</h1>
              <p className="text-sm text-text-muted mb-6">
                We've sent a reset link to <strong className="text-text-primary">{email}</strong>. Check your spam folder if it doesn't arrive within 2 minutes.
              </p>
              <button onClick={() => setState('request')} className="text-sm text-text-muted hover:text-text-primary transition-colors">
                ← Try a different email
              </button>
            </div>
          )}
          {state === 'reset' && !done && (
            <>
              <h1 className="font-['Space_Grotesk'] text-2xl font-bold mb-2">Set new password</h1>
              <p className="text-sm text-text-muted mb-6">Choose a strong password for your account.</p>
              {error && <div className="mb-4 p-3 rounded-lg bg-red-950/40 border border-accent-alert/30 text-sm text-accent-alert">{error}</div>}
              <form onSubmit={handleReset} className="space-y-4">
                {[
                  { label: 'New password', val: password, setter: setPassword },
                  { label: 'Confirm password', val: confirm, setter: setConfirm },
                ].map(({ label, val, setter }) => (
                  <div key={label}>
                    <label className="block text-xs font-medium text-text-muted mb-1.5">{label}</label>
                    <input
                      type="password" required value={val}
                      onChange={(e) => setter(e.target.value)}
                      placeholder="••••••••"
                      className="w-full bg-bg-surface-alt border border-border-subtle rounded-lg px-4 py-2.5 text-sm text-text-primary placeholder-text-muted focus:outline-none focus:border-accent-alert transition-colors"
                    />
                  </div>
                ))}
                <button type="submit" disabled={loading} className="w-full py-3 bg-accent-alert text-white font-semibold rounded-xl hover:bg-red-600 transition-colors disabled:opacity-60 text-sm">
                  {loading ? 'Resetting…' : 'Reset password'}
                </button>
              </form>
            </>
          )}
          {state === 'reset' && done && (
            <div className="text-center">
              <CheckCircle size={40} className="text-accent-trust mx-auto mb-4" />
              <h1 className="font-['Space_Grotesk'] text-2xl font-bold mb-2">Password reset</h1>
              <p className="text-sm text-text-muted mb-6">Your password has been updated. You can now log in.</p>
              <Link to="/login" className="inline-flex items-center gap-2 px-5 py-2.5 bg-accent-alert text-white font-semibold rounded-xl hover:bg-red-600 transition-colors text-sm">
                Log in
              </Link>
            </div>
          )}
          <div className="mt-6 pt-5 border-t border-border-subtle text-center">
            <Link to="/login" className="inline-flex items-center gap-1.5 text-xs text-text-muted hover:text-text-primary transition-colors">
              <ArrowLeft size={13} /> Back to login
            </Link>
          </div>
        </div>
      </div>
    </div>
  );
}

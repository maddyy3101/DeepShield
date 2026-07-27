import { useState } from 'react';
import { useAuthStore } from '../../store/authStore';
import { User, Lock, CheckCircle2 } from 'lucide-react';

export default function Profile() {
  const { user } = useAuthStore();
  const [saved, setSaved] = useState(false);
  const [pwSaved, setPwSaved] = useState(false);
  const [form, setForm] = useState({
    name: user?.name ?? '',
    designation: user?.designation ?? '',
    organization: user?.organization ?? '',
  });
  const [pwForm, setPwForm] = useState({ current: '', next: '', confirm: '' });
  const [pwError, setPwError] = useState('');

  const handleSave = (e: React.FormEvent) => {
    e.preventDefault();
    setSaved(true);
    setTimeout(() => setSaved(false), 3000);
  };

  const handlePwSave = (e: React.FormEvent) => {
    e.preventDefault();
    setPwError('');
    if (pwForm.next !== pwForm.confirm) { setPwError('Passwords do not match.'); return; }
    setPwSaved(true);
    setPwForm({ current: '', next: '', confirm: '' });
    setTimeout(() => setPwSaved(false), 3000);
  };

  return (
    <div className="max-w-2xl mx-auto px-6 py-10">
      <h1 className="font-['Space_Grotesk'] text-3xl font-bold mb-1">Account settings</h1>
      <p className="text-text-muted text-sm mb-10">{user?.email} · {user?.role}</p>

      <div className="space-y-6">
        <div className="p-7 rounded-2xl bg-bg-surface border border-border-subtle">
          <div className="flex items-center gap-3 mb-6">
            <div className="w-9 h-9 rounded-lg bg-bg-surface-alt border border-border-subtle flex items-center justify-center text-accent-trust">
              <User size={17} />
            </div>
            <h2 className="font-['Space_Grotesk'] font-bold text-lg">Profile information</h2>
          </div>
          <form onSubmit={handleSave} className="space-y-4">
            {[
              { field: 'name', label: 'Full name', placeholder: 'Alex Morgan' },
              { field: 'designation', label: 'Designation', placeholder: 'Senior Investigator' },
              { field: 'organization', label: 'Organization', placeholder: 'FBI Digital Forensics' },
            ].map(({ field, label, placeholder }) => (
              <div key={field}>
                <label className="block text-xs font-medium text-text-muted mb-1.5">{label}</label>
                <input
                  type="text" placeholder={placeholder}
                  value={(form as Record<string, string>)[field]}
                  onChange={(e) => setForm({ ...form, [field]: e.target.value })}
                  className="w-full bg-bg-surface-alt border border-border-subtle rounded-lg px-4 py-2.5 text-sm text-text-primary placeholder-text-muted focus:outline-none focus:border-accent-trust transition-colors"
                />
              </div>
            ))}
            <div className="flex items-center gap-3 pt-2">
              <button type="submit" className="px-5 py-2.5 bg-accent-trust text-bg-base font-semibold rounded-xl text-sm hover:opacity-90 transition-opacity">
                Save changes
              </button>
              {saved && <span className="flex items-center gap-1.5 text-xs text-accent-trust"><CheckCircle2 size={14} /> Saved</span>}
            </div>
          </form>
        </div>

        <div className="p-7 rounded-2xl bg-bg-surface border border-border-subtle">
          <div className="flex items-center gap-3 mb-6">
            <div className="w-9 h-9 rounded-lg bg-bg-surface-alt border border-border-subtle flex items-center justify-center text-accent-warn">
              <Lock size={17} />
            </div>
            <h2 className="font-['Space_Grotesk'] font-bold text-lg">Change password</h2>
          </div>
          {pwError && <div className="mb-4 p-3 rounded-lg bg-red-950/40 border border-accent-alert/30 text-sm text-accent-alert">{pwError}</div>}
          <form onSubmit={handlePwSave} className="space-y-4">
            {[
              { field: 'current', label: 'Current password' },
              { field: 'next', label: 'New password' },
              { field: 'confirm', label: 'Confirm new password' },
            ].map(({ field, label }) => (
              <div key={field}>
                <label className="block text-xs font-medium text-text-muted mb-1.5">{label}</label>
                <input
                  type="password" required
                  value={(pwForm as Record<string, string>)[field]}
                  onChange={(e) => setPwForm({ ...pwForm, [field]: e.target.value })}
                  placeholder="••••••••"
                  className="w-full bg-bg-surface-alt border border-border-subtle rounded-lg px-4 py-2.5 text-sm text-text-primary placeholder-text-muted focus:outline-none focus:border-accent-warn transition-colors"
                />
              </div>
            ))}
            <div className="flex items-center gap-3 pt-2">
              <button type="submit" className="px-5 py-2.5 bg-accent-warn text-bg-base font-semibold rounded-xl text-sm hover:opacity-90 transition-opacity">
                Update password
              </button>
              {pwSaved && <span className="flex items-center gap-1.5 text-xs text-accent-trust"><CheckCircle2 size={14} /> Updated</span>}
            </div>
          </form>
        </div>
      </div>
    </div>
  );
}

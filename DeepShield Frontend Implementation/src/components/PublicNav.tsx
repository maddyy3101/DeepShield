import { useState, useEffect } from 'react';
import { Link, useLocation } from 'react-router-dom';
import { ScanFace } from 'lucide-react';
import { useAuthStore } from '../store/authStore';

const navLinks = [
  { to: '/technology', label: 'Technology' },
  { to: '/documentation', label: 'Documentation' },
  { to: '/faq', label: 'FAQ' },
  { to: '/admin/login', label: 'Admin' },
];

export default function PublicNav() {
  const [scrolled, setScrolled] = useState(false);
  const [menuOpen, setMenuOpen] = useState(false);
  const location = useLocation();
  const { isAuthenticated, user, userType } = useAuthStore();

  useEffect(() => {
    const handler = () => setScrolled(window.scrollY > 40);
    window.addEventListener('scroll', handler);
    return () => window.removeEventListener('scroll', handler);
  }, []);

  const dashboardHref = userType === 'admin' || user?.role === 'ADMIN'
    ? '/admin/dashboard'
    : userType === 'individual' ? '/individual/home' : '/app/dashboard';

  return (
    <header
      className={`fixed top-0 left-0 right-0 z-50 transition-all duration-300 ${
        scrolled ? 'bg-bg-base border-b border-border-subtle' : 'bg-transparent'
      }`}
    >
      <div className="max-w-7xl mx-auto px-6 h-16 flex items-center justify-between">
        <Link to="/" className="flex items-center gap-2.5">
          <ScanFace size={28} className="text-accent-alert" />
          <span className="font-['Space_Grotesk'] font-bold text-xl text-text-primary">DeepShield</span>
        </Link>

        <nav className="hidden md:flex items-center gap-8">
          {navLinks.map((l) => (
            <Link
              key={l.to}
              to={l.to}
              className={`text-sm font-medium transition-colors ${
                location.pathname === l.to
                  ? 'text-text-primary border-b-2 border-accent-alert pb-0.5'
                  : 'text-text-muted hover:text-text-primary'
              }`}
            >
              {l.label}
            </Link>
          ))}
        </nav>

        <div className="hidden md:flex items-center gap-3">
          {isAuthenticated ? (
            <Link
              to={dashboardHref}
              className="px-4 py-2 bg-accent-alert text-white text-sm font-semibold rounded-lg hover:bg-red-600 transition-colors"
            >
              Dashboard
            </Link>
          ) : (
            <Link
              to="/get-started"
              className="px-4 py-2 bg-accent-alert text-white text-sm font-semibold rounded-lg hover:bg-red-600 transition-colors"
            >
              Log in
            </Link>
          )}
        </div>

        <button
          className="md:hidden text-text-muted"
          onClick={() => setMenuOpen(!menuOpen)}
        >
          <svg width="24" height="24" fill="none" stroke="currentColor" strokeWidth="2">
            {menuOpen ? <><line x1="18" y1="6" x2="6" y2="18" /><line x1="6" y1="6" x2="18" y2="18" /></> : <><line x1="3" y1="6" x2="21" y2="6" /><line x1="3" y1="12" x2="21" y2="12" /><line x1="3" y1="18" x2="21" y2="18" /></>}
          </svg>
        </button>
      </div>

      {menuOpen && (
        <div className="md:hidden bg-bg-surface border-t border-border-subtle px-6 py-4 flex flex-col gap-4">
          {navLinks.map((l) => (
            <Link key={l.to} to={l.to} className="text-sm text-text-muted" onClick={() => setMenuOpen(false)}>{l.label}</Link>
          ))}
          <Link to="/get-started" className="text-sm font-semibold text-accent-alert" onClick={() => setMenuOpen(false)}>Log in →</Link>
        </div>
      )}
    </header>
  );
}

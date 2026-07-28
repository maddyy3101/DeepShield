import { Link, useLocation, useNavigate } from 'react-router-dom';
import { ScanFace, LayoutDashboard, FolderOpen, PlusCircle, User, LogOut } from 'lucide-react';
import { useAuthStore } from '../store/authStore';

const navItems = [
  { to: '/app/dashboard', icon: LayoutDashboard, label: 'Dashboard' },
  { to: '/app/new-analysis', icon: PlusCircle, label: 'New Analysis' },
  { to: '/app/cases', icon: FolderOpen, label: 'My Cases' },
  { to: '/app/profile', icon: User, label: 'Profile' },
];

export default function AppNav() {
  const location = useLocation();
  const navigate = useNavigate();
  const { user, logout } = useAuthStore();

  const handleLogout = () => {
    logout();
    navigate('/login');
  };

  return (
    <header className="bg-bg-surface border-b border-border-subtle sticky top-0 z-40">
      <div className="max-w-7xl mx-auto px-6 h-14 flex items-center justify-between">
        <div className="flex items-center gap-8">
          <Link to="/app/dashboard" className="flex items-center gap-2">
            <ScanFace size={22} className="text-accent-alert" />
            <span className="font-['Space_Grotesk'] font-bold text-base text-text-primary">DeepShield</span>
          </Link>
          <nav className="hidden md:flex items-center gap-1">
            {navItems
              .filter(({ to }) => !(to === '/app/new-analysis' && user?.role === 'INVESTIGATOR'))
              .map(({ to, icon: Icon, label }) => {
                const active = location.pathname === to || location.pathname.startsWith(to + '/');
                return (
                  <Link
                    key={to}
                    to={to}
                    className={`flex items-center gap-2 px-3 py-1.5 rounded-lg text-sm font-medium transition-colors ${
                      active ? 'bg-bg-surface-alt text-text-primary' : 'text-text-muted hover:text-text-primary hover:bg-bg-surface-alt'
                    }`}
                  >
                    <Icon size={15} />
                    {label}
                  </Link>
                );
              })}
          </nav>
        </div>
        <div className="flex items-center gap-3">
          <span className="text-xs text-text-muted hidden sm:block">{user?.name}</span>
          <span className="text-xs px-2 py-0.5 rounded bg-bg-surface-alt border border-border-subtle text-text-muted">{user?.role}</span>
          <button onClick={handleLogout} className="p-1.5 text-text-muted hover:text-text-primary transition-colors" title="Log out">
            <LogOut size={16} />
          </button>
        </div>
      </div>
    </header>
  );
}

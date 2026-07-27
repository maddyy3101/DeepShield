import { Link, useLocation, useNavigate } from 'react-router-dom';
import { ScanFace, BarChart3, Users, FolderOpen, ScrollText, LogOut } from 'lucide-react';
import { useAuthStore } from '../store/authStore';

const navItems = [
  { to: '/admin/dashboard', icon: BarChart3, label: 'Dashboard' },
  { to: '/admin/users', icon: Users, label: 'Users' },
  { to: '/admin/cases', icon: FolderOpen, label: 'All Cases' },
  { to: '/admin/audit-log', icon: ScrollText, label: 'Audit Log' },
];

export default function AdminNav() {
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
          <Link to="/admin/dashboard" className="flex items-center gap-2">
            <ScanFace size={22} className="text-accent-alert" />
            <span className="font-['Space_Grotesk'] font-bold text-base text-text-primary">DeepShield <span className="text-xs text-accent-warn font-normal ml-1">ADMIN</span></span>
          </Link>
          <nav className="hidden md:flex items-center gap-1">
            {navItems.map(({ to, icon: Icon, label }) => {
              const active = location.pathname === to;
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
          <button onClick={handleLogout} className="p-1.5 text-text-muted hover:text-text-primary transition-colors" title="Log out">
            <LogOut size={16} />
          </button>
        </div>
      </div>
    </header>
  );
}

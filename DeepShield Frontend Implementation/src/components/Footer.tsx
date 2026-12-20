import { Link } from 'react-router-dom';
import { ScanFace, ExternalLink } from 'lucide-react';

export default function Footer() {
  return (
    <footer className="bg-bg-surface border-t border-border-subtle">
      <div className="max-w-7xl mx-auto px-6 py-14">
        <div className="grid grid-cols-2 md:grid-cols-4 gap-10 mb-12">
          <div className="col-span-2 md:col-span-1">
            <Link to="/" className="flex items-center gap-2 mb-4">
              <ScanFace size={22} className="text-accent-alert" />
              <span className="font-['Space_Grotesk'] font-bold text-lg text-text-primary">DeepShield</span>
            </Link>
            <p className="text-sm text-text-muted leading-relaxed max-w-xs">
              Court-grade deepfake forensics for investigators, analysts, and legal teams.
            </p>
          </div>
          <div>
            <p className="text-xs font-semibold uppercase tracking-widest text-text-muted mb-4">Product</p>
            <ul className="space-y-2.5">
              {[['Technology', '/technology'], ['Documentation', '/documentation'], ['FAQ', '/faq']].map(([label, to]) => (
                <li key={to}><Link to={to} className="text-sm text-text-muted hover:text-text-primary transition-colors">{label}</Link></li>
              ))}
            </ul>
          </div>
          <div>
            <p className="text-xs font-semibold uppercase tracking-widest text-text-muted mb-4">Company</p>
            <ul className="space-y-2.5">
              {[['About', '#'], ['Contact', '#'], ['Privacy Policy', '#']].map(([label, to]) => (
                <li key={label}><Link to={to} className="text-sm text-text-muted hover:text-text-primary transition-colors">{label}</Link></li>
              ))}
            </ul>
          </div>
          <div>
            <p className="text-xs font-semibold uppercase tracking-widest text-text-muted mb-4">Platform</p>
            <ul className="space-y-2.5">
              {[['Log in', '/login'], ['Register', '/login']].map(([label, to]) => (
                <li key={label}><Link to={to} className="text-sm text-text-muted hover:text-text-primary transition-colors">{label}</Link></li>
              ))}
            </ul>
          </div>
        </div>
        <div className="border-t border-border-subtle pt-8 flex flex-col md:flex-row items-center justify-between gap-4">
          <p className="text-xs text-text-muted">© 2025 DeepShield. All rights reserved.</p>
          <div className="flex items-center gap-4">
            {[['GitHub', 'https://github.com/maddyy3101/DeepShield'], ['LinkedIn', 'https://www.linkedin.com/in/madhesh-pr'], ['Contact', '#']].map(([label, href]) => (
              <a key={label} href={href} className="text-text-muted hover:text-text-primary transition-colors flex items-center gap-1 text-xs">
                <ExternalLink size={14} /> {label}
              </a>
            ))}
          </div>
        </div>
      </div>
    </footer>
  );
}

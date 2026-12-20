import { Link, useNavigate } from 'react-router-dom';
import { motion } from 'framer-motion';
import { ScanFace, User, Building2, ChevronRight } from 'lucide-react';
import GlowTile from '../components/GlowTile';

const options = [
  {
    id: 'individual',
    icon: User,
    title: 'Individual',
    desc: 'Journalists, researchers, and independent analysts verifying media on their own behalf.',
    route: '/login-individual',
    tileClass: 'border-accent-trust hover:border-accent-trust bg-accent-trust/5',
    accent: 'trust',
    iconColor: 'text-accent-trust',
    badge: 'Personal account',
  },
  {
    id: 'organization',
    icon: Building2,
    title: 'Organization',
    desc: 'Law enforcement agencies, legal teams, newsrooms, and enterprise forensics departments.',
    route: '/login',
    tileClass: 'border-accent-alert hover:border-accent-alert bg-accent-alert/5',
    accent: 'alert',
    iconColor: 'text-accent-alert',
    badge: 'Team account',
  },
] as const;

export default function GetStarted() {
  const navigate = useNavigate();

  return (
    <div className="min-h-screen bg-bg-base flex items-center justify-center px-4">
      <div className="w-full max-w-2xl">
        <motion.div
          initial={{ opacity: 0, y: 20 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ duration: 0.4 }}
          className="text-center mb-10"
        >
          <Link to="/" className="inline-flex items-center gap-2 mb-8">
            <ScanFace size={28} className="text-accent-alert" />
            <span className="font-['Space_Grotesk'] font-bold text-xl text-text-primary">DeepShield</span>
          </Link>
          <h1 className="font-['Space_Grotesk'] text-3xl font-bold text-text-primary mb-3">
            Who are you signing up as?
          </h1>
          <p className="text-text-muted text-sm max-w-sm mx-auto">
            Choose the account type that fits your use case. You can always contact us to upgrade later.
          </p>
        </motion.div>

        <div className="grid sm:grid-cols-2 gap-5">
          {options.map(({ id, icon: Icon, title, desc, route, tileClass, accent, iconColor, badge }, i) => (
            <GlowTile
              key={id}
              accent={accent}
              index={i}
              onClick={() => navigate(route)}
              className={`p-8 rounded-2xl border-2 text-left transition-colors ${tileClass}`}
            >
              <div className="absolute top-4 right-4">
                <span className="text-xs px-2 py-0.5 rounded-full bg-bg-surface border border-border-subtle text-text-muted">
                  {badge}
                </span>
              </div>
              <div className={`w-12 h-12 rounded-xl bg-bg-surface border border-border-subtle flex items-center justify-center mb-5 transition-shadow duration-300 group-hover/tile:shadow-[0_0_24px_rgba(var(--tile-glow),0.65)] group-focus-within/tile:shadow-[0_0_24px_rgba(var(--tile-glow),0.65)] ${iconColor}`}>
                <Icon size={24} />
              </div>
              <h2 className="font-['Space_Grotesk'] text-xl font-bold text-text-primary mb-2 flex items-center gap-2">
                {title}
                <ChevronRight size={18} className="opacity-0 group-hover:opacity-100 transition-opacity -ml-1" />
              </h2>
              <p className="text-sm text-text-muted leading-relaxed">{desc}</p>
            </GlowTile>
          ))}
        </div>

        <motion.p
          initial={{ opacity: 0 }}
          animate={{ opacity: 1 }}
          transition={{ delay: 0.35 }}
          className="text-center text-xs text-text-muted mt-8"
        >
          Platform administrator?{' '}
          <Link to="/admin/login" className="text-accent-warn hover:underline">
            Admin login →
          </Link>
        </motion.p>
      </div>
    </div>
  );
}

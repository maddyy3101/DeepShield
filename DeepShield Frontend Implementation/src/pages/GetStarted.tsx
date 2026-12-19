import type { CSSProperties, PointerEvent, ReactNode } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { motion, useMotionValue, useReducedMotion, useSpring } from 'framer-motion';
import { ScanFace, User, Building2, ChevronRight } from 'lucide-react';

const options = [
  {
    id: 'individual',
    icon: User,
    title: 'Individual',
    desc: 'Journalists, researchers, and independent analysts verifying media on their own behalf.',
    route: '/login-individual',
    accent: 'border-accent-trust hover:border-accent-trust bg-accent-trust/5',
    glow: '34, 211, 238',
    iconColor: 'text-accent-trust',
    badge: 'Personal account',
  },
  {
    id: 'organization',
    icon: Building2,
    title: 'Organization',
    desc: 'Law enforcement agencies, legal teams, newsrooms, and enterprise forensics departments.',
    route: '/login',
    accent: 'border-accent-alert hover:border-accent-alert bg-accent-alert/5',
    glow: '225, 29, 46',
    iconColor: 'text-accent-alert',
    badge: 'Team account',
  },
] as const;

const spotlightSpring = { stiffness: 220, damping: 26 };
const tileSpring = { type: 'spring', stiffness: 300, damping: 24 } as const;

function GlowTile({ glow, index, onClick, className, children }: {
  glow: string;
  index: number;
  onClick: () => void;
  className: string;
  children: ReactNode;
}) {
  const reduceMotion = useReducedMotion();
  const pointerX = useMotionValue(0);
  const pointerY = useMotionValue(0);
  const spotlightX = useSpring(pointerX, spotlightSpring);
  const spotlightY = useSpring(pointerY, spotlightSpring);

  function moveSpotlight(event: PointerEvent<HTMLButtonElement>) {
    const bounds = event.currentTarget.getBoundingClientRect();
    const x = event.clientX - bounds.left;
    const y = event.clientY - bounds.top;
    pointerX.set(x);
    pointerY.set(y);
    if (event.type === 'pointerenter') {
      spotlightX.jump(x);
      spotlightY.jump(y);
    }
  }

  return (
    <motion.div
      initial={reduceMotion ? false : { opacity: 0, y: 16 }}
      animate={{ opacity: 1, y: 0, transition: { delay: 0.1 + index * 0.08, duration: 0.4 } }}
      whileHover={reduceMotion ? undefined : { y: -6, scale: 1.02, rotateX: 2 }}
      transition={tileSpring}
      className="group/tile relative isolate"
      style={{ '--tile-glow': glow, willChange: 'transform, opacity' } as CSSProperties}
    >
      <span
        aria-hidden="true"
        className="pointer-events-none absolute -inset-4 -z-10 rounded-2xl opacity-0 blur-3xl transition-opacity duration-500 group-hover/tile:opacity-70 group-focus-within/tile:opacity-70"
        style={{
          background: `radial-gradient(ellipse at center, rgba(${glow}, 0.75), transparent 75%)`,
          transform: 'translateZ(0)',
          willChange: 'opacity',
        }}
      />
      <span
        aria-hidden="true"
        className="pointer-events-none absolute -inset-px -z-10 rounded-2xl opacity-0 blur-md transition-opacity duration-300 group-hover/tile:opacity-100 group-focus-within/tile:opacity-100"
        style={{
          boxShadow: `0 0 0 2px rgba(${glow}, 0.65), 0 0 28px rgba(${glow}, 0.55)`,
          transform: 'translateZ(0)',
          willChange: 'opacity',
        }}
      />
      <motion.button
        type="button"
        data-no-glow
        onClick={onClick}
        onPointerEnter={reduceMotion ? undefined : moveSpotlight}
        onPointerMove={reduceMotion ? undefined : moveSpotlight}
        whileTap={reduceMotion ? undefined : { scale: 0.99 }}
        transition={tileSpring}
        className={`group relative isolate h-full w-full overflow-hidden ${className}`}
      >
        {!reduceMotion && (
          <motion.span
            aria-hidden="true"
            className="pointer-events-none absolute -left-40 -top-40 -z-10 size-80 rounded-full opacity-0 blur-2xl transition-opacity duration-300 group-hover:opacity-100"
            style={{
              x: spotlightX,
              y: spotlightY,
              background: `radial-gradient(circle, rgba(${glow}, 0.35), transparent 70%)`,
              willChange: 'transform, opacity',
            }}
            transformTemplate={(_, transform) => `translateZ(0) ${transform === 'none' ? '' : transform}`}
          />
        )}
        {children}
      </motion.button>
    </motion.div>
  );
}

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
          {options.map(({ id, icon: Icon, title, desc, route, accent, glow, iconColor, badge }, i) => (
            <GlowTile
              key={id}
              glow={glow}
              index={i}
              onClick={() => navigate(route)}
              className={`p-8 rounded-2xl border-2 text-left transition-colors ${accent}`}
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

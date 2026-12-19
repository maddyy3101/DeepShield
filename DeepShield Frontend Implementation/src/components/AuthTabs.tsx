import { useCallback, useId, useState, type ReactNode } from 'react';
import { AnimatePresence, LayoutGroup, motion, useIsPresent, useReducedMotion, type Transition, type Variants } from 'framer-motion';

type AuthTab = 'login' | 'register';

const tabs = [
  { value: 'login', label: 'Log in' },
  { value: 'register', label: 'Create account' },
] as const;

const pillSpring: Transition = { type: 'spring', stiffness: 520, damping: 38, mass: 0.8 };
const heightSpring: Transition = { type: 'spring', stiffness: 260, damping: 32, mass: 0.9 };
const slideTransition: Transition = { duration: 0.34, ease: [0.22, 1, 0.36, 1] };

const slideVariants: Variants = {
  enter: (direction: number) => ({
    opacity: 0,
    x: 48 * direction,
    rotateY: -8 * direction,
    scale: 0.97,
    filter: 'blur(14px)',
  }),
  center: { opacity: 1, x: 0, rotateY: 0, scale: 1, filter: 'blur(0px)' },
  exit: (direction: number) => ({
    opacity: 0,
    x: -48 * direction,
    rotateY: 8 * direction,
    scale: 0.97,
    filter: 'blur(14px)',
  }),
};

export function AuthTabBar({ tab, onChange }: { tab: AuthTab; onChange: (tab: AuthTab) => void }) {
  const layoutId = useId();

  return (
    <LayoutGroup id={layoutId}>
      <div role="group" aria-label="Account access" className="flex rounded-xl bg-bg-surface border border-border-subtle p-1 gap-1">
        {tabs.map(({ value, label }) => (
          <button
            key={value}
            type="button"
            data-no-glow
            aria-pressed={tab === value}
            onClick={() => onChange(value)}
            className={`relative flex-1 py-2 text-sm font-medium rounded-lg transition-colors ${tab === value ? 'text-text-primary' : 'text-text-muted hover:text-text-primary'}`}
          >
            {tab === value && (
              <motion.span
                layoutId="auth-tab-pill"
                className="absolute inset-0 rounded-lg bg-bg-surface-alt"
                transition={pillSpring}
                style={{ willChange: 'transform' }}
              />
            )}
            <span className="relative z-10">{label}</span>
          </button>
        ))}
      </div>
    </LayoutGroup>
  );
}

function SlidingForm({ children, direction, measure }: {
  children: ReactNode;
  direction: number;
  measure: (node: HTMLDivElement | null) => (() => void) | undefined;
}) {
  const isPresent = useIsPresent();

  return (
    <motion.div
      inert={!isPresent}
      custom={direction}
      variants={slideVariants}
      initial="enter"
      animate="center"
      exit="exit"
      transition={slideTransition}
      transformTemplate={(_, transform) => `translateZ(0) ${transform === 'none' ? '' : transform}`}
      style={{ willChange: 'transform, opacity, filter' }}
    >
      <div ref={measure}>{children}</div>
    </motion.div>
  );
}

export function AuthTabPanel({ tab, children }: { tab: AuthTab; children: ReactNode }) {
  const reduceMotion = useReducedMotion();
  const [height, setHeight] = useState<number>();
  const direction = tab === 'register' ? 1 : -1;

  const measure = useCallback((node: HTMLDivElement | null) => {
    if (!node) return;

    const updateHeight = () => setHeight(node.offsetHeight);
    updateHeight();
    const observer = new ResizeObserver(updateHeight);
    observer.observe(node);
    return () => observer.disconnect();
  }, []);

  if (reduceMotion) return <div key={tab}>{children}</div>;

  return (
    <motion.div
      initial={false}
      animate={{ height: height ?? 'auto' }}
      transition={heightSpring}
      // Extend the clipping area around the measured form to leave room for button shadows.
      style={{ perspective: 1000, overflow: 'clip', boxSizing: 'content-box', padding: '32px 64px', margin: '-32px -64px' }}
    >
      <AnimatePresence mode="wait" initial={false} custom={direction}>
        <SlidingForm key={tab} direction={direction} measure={measure}>
          {children}
        </SlidingForm>
      </AnimatePresence>
    </motion.div>
  );
}

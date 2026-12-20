import type { CSSProperties, PointerEvent, ReactNode } from 'react';
import { motion, useMotionValue, useReducedMotion, useSpring } from 'framer-motion';

const accentColors = { trust: '34, 211, 238', alert: '225, 29, 46' };
const spotlightSpring = { stiffness: 220, damping: 26 };
const tileSpring = { type: 'spring', stiffness: 300, damping: 24 } as const;

export default function GlowTile({ accent, index, onClick, className, children }: {
  accent: 'trust' | 'alert';
  index: number;
  onClick: () => void;
  className: string;
  children: ReactNode;
}) {
  const glow = accentColors[accent];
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

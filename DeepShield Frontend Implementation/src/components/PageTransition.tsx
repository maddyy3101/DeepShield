import type { ReactNode } from 'react';
import { AnimatePresence, motion, useIsPresent, useReducedMotion, type Transition } from 'framer-motion';
import { useLocation, useOutlet } from 'react-router-dom';

const transition: Transition = { duration: 0.45, ease: [0.22, 1, 0.36, 1] };

function FrozenOutlet({ outlet }: { outlet: ReactNode }) {
  const isPresent = useIsPresent();

  return (
    <motion.div
      inert={!isPresent}
      initial={{ opacity: 0, y: 28, scale: 0.985, rotateX: 4, filter: 'blur(12px)' }}
      animate={{ opacity: 1, y: 0, scale: 1, rotateX: 0, filter: 'blur(0px)' }}
      exit={{ opacity: 0, y: -16, scale: 0.99, rotateX: -2, filter: 'blur(8px)' }}
      transition={transition}
      transformTemplate={(_, transform) => `translateZ(0) ${transform === 'none' ? '' : transform}`}
      style={{
        willChange: 'transform, opacity, filter',
        backfaceVisibility: 'hidden',
        transformOrigin: '50% 0%',
      }}
    >
      {outlet}
    </motion.div>
  );
}

export default function PageTransition() {
  const { pathname } = useLocation();
  const outlet = useOutlet();
  const reduceMotion = useReducedMotion();

  if (reduceMotion) return <>{outlet}</>;

  return (
    <div style={{ perspective: 1400, overflowX: 'clip' }}>
      <AnimatePresence mode="wait" initial={true}>
        {/* AnimatePresence retains this element and its outlet prop during exit. */}
        <FrozenOutlet key={pathname} outlet={outlet} />
      </AnimatePresence>
    </div>
  );
}

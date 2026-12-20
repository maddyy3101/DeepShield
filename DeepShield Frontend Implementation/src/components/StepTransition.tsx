import type { Key, ReactNode } from 'react';
import { AnimatePresence, motion, useIsPresent, useReducedMotion, type Transition } from 'framer-motion';

const transition: Transition = { duration: 0.38, ease: [0.22, 1, 0.36, 1] };

function SlidingStep({ children }: { children: ReactNode }) {
  const isPresent = useIsPresent();

  return (
    <motion.div
      inert={!isPresent}
      initial={{ opacity: 0, x: 40, scale: 0.98, filter: 'blur(12px)' }}
      animate={{ opacity: 1, x: 0, scale: 1, filter: 'blur(0px)' }}
      exit={{ opacity: 0, x: -40, scale: 0.98, filter: 'blur(10px)' }}
      transition={transition}
      transformTemplate={(_, transform) => `translateZ(0) ${transform === 'none' ? '' : transform}`}
      style={{ willChange: 'transform, opacity, filter' }}
    >
      {children}
    </motion.div>
  );
}

export default function StepTransition({ stepKey, children }: { stepKey: Key; children: ReactNode }) {
  const reduceMotion = useReducedMotion();

  if (reduceMotion) return <div key={stepKey}>{children}</div>;

  return (
    <div style={{ perspective: 1200, overflowX: 'clip', paddingInline: 64, marginInline: -64 }}>
      <AnimatePresence mode="wait" initial={false}>
        <SlidingStep key={stepKey}>{children}</SlidingStep>
      </AnimatePresence>
    </div>
  );
}

import { motion } from 'framer-motion';
import { Cpu, Activity, Clock, Fingerprint, Eye } from 'lucide-react';

const branches = [
  { icon: Eye, title: 'Spatial Analysis', color: 'text-accent-alert', desc: 'Convolutional neural network (EfficientNet-B7) detects visual artifacts: lighting inconsistencies, blending seams, and compression anomalies at the pixel level. Operates on full-resolution frames, not downsampled thumbnails.' },
  { icon: Activity, title: 'Frequency / DCT Analysis', color: 'text-accent-trust', desc: 'Discrete Cosine Transform decomposition reveals suppressed high-frequency coefficients — a hallmark of GAN-generated faces. Operates in the frequency domain entirely independently of the spatial branch.' },
  { icon: Clock, title: 'Temporal Consistency', color: 'text-accent-warn', desc: 'Bidirectional LSTM over frame sequences checks for unnatural motion continuity, irregular blink patterns, and head-pose drift that single-frame models miss.' },
];

export default function Technology() {
  return (
    <div className="bg-bg-base text-text-primary pt-24 pb-20">
      <div className="max-w-4xl mx-auto px-6">
        <motion.div initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} transition={{ duration: 0.5 }} className="mb-16">
          <p className="text-xs uppercase tracking-widest text-accent-alert mb-3 font-semibold">Technology</p>
          <h1 className="font-['Space_Grotesk'] text-4xl md:text-5xl font-bold mb-6">Multi-branch forensic architecture</h1>
          <p className="text-text-muted text-lg leading-relaxed">
            DeepShield's detection pipeline runs three independent analysis branches in parallel. Each branch is a specialist — their outputs are fused only at the final verdict stage, preventing correlated failures.
          </p>
        </motion.div>

        <div className="grid gap-5 mb-16">
          {branches.map((b, i) => (
            <motion.div
              key={b.title}
              initial={{ opacity: 0, x: -20 }}
              whileInView={{ opacity: 1, x: 0 }}
              viewport={{ once: true }}
              transition={{ delay: i * 0.1, duration: 0.45 }}
              className="p-7 rounded-xl bg-bg-surface border border-border-subtle"
            >
              <div className="flex items-start gap-5">
                <div className={`w-10 h-10 rounded-lg bg-bg-surface-alt border border-border-subtle flex items-center justify-center flex-shrink-0 ${b.color}`}>
                  <b.icon size={20} />
                </div>
                <div>
                  <h3 className="font-['Space_Grotesk'] font-bold text-lg mb-2">{b.title}</h3>
                  <p className="text-text-muted leading-relaxed text-sm">{b.desc}</p>
                </div>
              </div>
            </motion.div>
          ))}
        </div>

        <motion.div initial={{ opacity: 0, y: 20 }} whileInView={{ opacity: 1, y: 0 }} viewport={{ once: true }} className="mb-16">
          <h2 className="font-['Space_Grotesk'] text-2xl font-bold mb-4 flex items-center gap-3"><Fingerprint size={22} className="text-accent-alert" /> Manipulation Attribution</h2>
          <div className="p-6 rounded-xl bg-bg-surface border border-accent-alert/20">
            <p className="text-text-muted leading-relaxed mb-4">
              Beyond binary real/fake classification, DeepShield identifies the specific manipulation technique. This is the platform's primary research contribution: a multi-class attribution head trained on a curated taxonomy of 14 manipulation methods.
            </p>
            <div className="grid sm:grid-cols-2 gap-3">
              {['FaceSwap (SimSwap/FSGAN)', 'Expression Transfer', 'Lip-sync Manipulation', 'Full Face Synthesis (StyleGAN3)', 'Identity Morphing', 'Attribute Editing'].map((t) => (
                <div key={t} className="flex items-center gap-2 text-sm">
                  <span className="w-1.5 h-1.5 rounded-full bg-accent-alert flex-shrink-0" />
                  <span className="text-text-muted">{t}</span>
                </div>
              ))}
            </div>
          </div>
        </motion.div>

        <motion.div initial={{ opacity: 0, y: 20 }} whileInView={{ opacity: 1, y: 0 }} viewport={{ once: true }}>
          <h2 className="font-['Space_Grotesk'] text-2xl font-bold mb-4 flex items-center gap-3"><Cpu size={22} className="text-accent-trust" /> Explainability (Grad-CAM)</h2>
          <p className="text-text-muted leading-relaxed">
            Every positive detection is accompanied by Gradient-weighted Class Activation Maps (Grad-CAM), visualizing the exact spatial regions that activated the detection. These heatmaps can be presented alongside the original footage in court to show — not just claim — what the model found suspicious.
          </p>
        </motion.div>
      </div>
    </div>
  );
}

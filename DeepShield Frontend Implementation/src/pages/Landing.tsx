import { Link } from 'react-router-dom';
import { motion, easeOut } from 'framer-motion';
import {
  Upload, GitBranch, Eye, Fingerprint, FileCheck,
  ScanEye, Layers, Cpu, FileText, ChevronRight
} from 'lucide-react';

const roadmapSteps = [
  { icon: Upload, label: 'Upload Evidence', desc: 'Submit video or photo evidence through an encrypted, chain-of-custody-preserving upload channel.' },
  { icon: GitBranch, label: 'Multi-Branch Analysis', desc: 'Parallel spatial, frequency/DCT, and temporal forensics run simultaneously — no single-point-of-failure analysis.' },
  { icon: Eye, label: 'Explainability Layer', desc: 'Grad-CAM heatmaps reveal exactly which pixels triggered the detection — no black-box verdict.' },
  { icon: Fingerprint, label: 'Manipulation Attribution', desc: 'Identifies the specific GAN architecture or face-swap technique used, enabling source attribution.' },
  { icon: FileCheck, label: 'Verdict & Court Report', desc: 'Structured PDF report with methodology, confidence intervals, and artifact evidence — defensible in court.' },
];

const features = [
  { icon: ScanEye, title: 'Frame-level forensics', desc: 'Per-frame artifact confidence scores across all dimensions — not a single averaged verdict.' },
  { icon: Layers, title: 'Technique attribution', desc: 'Identifies the specific manipulation method: face-swap, expression transfer, lip-sync, or full synthesis.' },
  { icon: Cpu, title: 'Explainable heatmaps', desc: 'Grad-CAM overlays localize the exact spatial regions that drove the model\'s decision.' },
  { icon: FileText, title: 'Court-ready PDF reports', desc: 'ISO-compliant forensics reports with chain of custody, methodology, and confidence documentation.' },
];

const fadeUp = {
  hidden: { opacity: 0, y: 24 },
  visible: (i: number) => ({ opacity: 1, y: 0, transition: { delay: i * 0.12, duration: 0.5, ease: easeOut } }),
};

export default function Landing() {
  return (
    <div className="bg-bg-base text-text-primary">
      {/* Hero */}
      <section className="relative min-h-screen flex items-center pt-16">
        <div
          className="absolute inset-0 opacity-30"
          style={{ backgroundImage: 'radial-gradient(ellipse 80% 60% at 50% 0%, rgba(225,29,46,0.18) 0%, transparent 70%)' }}
        />
        <div
          className="absolute inset-0 opacity-10"
          style={{ backgroundImage: 'repeating-linear-gradient(0deg, transparent, transparent 39px, rgba(36,40,50,0.8) 39px, rgba(36,40,50,0.8) 40px), repeating-linear-gradient(90deg, transparent, transparent 39px, rgba(36,40,50,0.8) 39px, rgba(36,40,50,0.8) 40px)' }}
        />
        <div className="relative max-w-7xl mx-auto px-6 py-24 grid md:grid-cols-2 gap-16 items-center">
          <div>
            <div className="inline-flex items-center gap-2 px-3 py-1 rounded-full border border-border-subtle bg-bg-surface text-xs text-text-muted mb-8">
              <span className="w-1.5 h-1.5 rounded-full bg-accent-alert animate-pulse" />
              DeepShield v2.3 — Multi-branch forensics engine
            </div>
            <h1 className="font-['Space_Grotesk'] text-4xl md:text-5xl lg:text-6xl font-bold leading-tight text-text-primary mb-6">
              Deepfake forensics you can{' '}
              <span className="text-accent-alert">defend in front of a court</span>,
              not just a chart.
            </h1>
            <p className="text-lg text-text-muted leading-relaxed mb-10 max-w-lg">
              DeepShield combines spatial, frequency, and temporal analysis with Grad-CAM explainability to produce evidence that stands up to expert cross-examination.
            </p>
            <div className="flex flex-wrap gap-4">
              <Link
                to="/get-started"
                className="inline-flex items-center gap-2 px-6 py-3 bg-accent-alert text-white font-semibold rounded-xl hover:bg-red-600 transition-colors"
              >
                Get started <ChevronRight size={16} />
              </Link>
              <Link
                to="/technology"
                className="inline-flex items-center gap-2 px-6 py-3 bg-bg-surface border border-border-subtle text-text-primary font-semibold rounded-xl hover:border-text-muted transition-colors"
              >
                How it works
              </Link>
            </div>
          </div>
          <div className="hidden md:block">
            <div className="relative rounded-2xl overflow-hidden border border-border-subtle bg-bg-surface">
              <img
                src="https://images.unsplash.com/photo-1620712943543-bcc4688e7485?w=700&h=500&fit=crop&auto=format"
                alt="Deepfake detection heatmap visualization"
                className="w-full object-cover opacity-70"
              />
              <div className="absolute bottom-0 left-0 right-0 p-5 bg-gradient-to-t from-bg-surface to-transparent">
                <div className="flex items-center gap-3">
                  <div className="w-2 h-2 rounded-full bg-accent-alert" />
                  <span className="text-sm font-semibold text-accent-alert">FAKE — 94.7% confidence</span>
                </div>
                <p className="text-xs text-text-muted mt-1">Blending seam detected @ frame 204 · DCT suppression · Synthetic eye texture</p>
              </div>
            </div>
          </div>
        </div>
      </section>

      {/* Roadmap */}
      <section className="py-24 max-w-4xl mx-auto px-6">
        <motion.div
          initial={{ opacity: 0, y: 20 }}
          whileInView={{ opacity: 1, y: 0 }}
          viewport={{ once: true }}
          transition={{ duration: 0.5 }}
          className="text-center mb-16"
        >
          <h2 className="font-['Space_Grotesk'] text-3xl md:text-4xl font-bold mb-4">How an analysis works</h2>
          <p className="text-text-muted max-w-xl mx-auto">From upload to court-ready report in minutes. Every step is logged, reproducible, and explainable.</p>
        </motion.div>
        <div className="relative">
          <div className="absolute left-6 top-6 bottom-6 w-px bg-border-subtle" />
          <div className="space-y-0">
            {roadmapSteps.map((step, i) => (
              <motion.div
                key={step.label}
                custom={i}
                initial="hidden"
                whileInView="visible"
                viewport={{ once: true }}
                variants={fadeUp}
                className="relative pl-16 pb-12 last:pb-0"
              >
                <div className="absolute left-0 w-12 h-12 rounded-xl bg-bg-surface border border-border-subtle flex items-center justify-center text-accent-alert">
                  <step.icon size={20} />
                </div>
                <div className="absolute left-5 top-12 bottom-0 w-px bg-border-subtle last:hidden" />
                <h3 className="font-['Space_Grotesk'] text-lg font-bold mb-1.5">{step.label}</h3>
                <p className="text-text-muted text-sm leading-relaxed">{step.desc}</p>
              </motion.div>
            ))}
          </div>
        </div>
      </section>

      {/* Feature grid */}
      <section className="py-24 bg-bg-surface">
        <div className="max-w-7xl mx-auto px-6">
          <motion.div
            initial={{ opacity: 0, y: 20 }}
            whileInView={{ opacity: 1, y: 0 }}
            viewport={{ once: true }}
            transition={{ duration: 0.5 }}
            className="text-center mb-14"
          >
            <h2 className="font-['Space_Grotesk'] text-3xl md:text-4xl font-bold mb-4">Built for evidence, not demo slides</h2>
            <p className="text-text-muted max-w-xl mx-auto">Every feature is designed around the evidentiary requirements of legal proceedings.</p>
          </motion.div>
          <div className="grid sm:grid-cols-2 lg:grid-cols-4 gap-5">
            {features.map((f, i) => (
              <motion.div
                key={f.title}
                custom={i}
                initial="hidden"
                whileInView="visible"
                viewport={{ once: true }}
                variants={fadeUp}
                className="p-6 rounded-xl bg-bg-surface-alt border border-border-subtle hover:border-text-muted transition-colors"
              >
                <div className="w-10 h-10 rounded-lg bg-bg-surface border border-border-subtle flex items-center justify-center text-accent-alert mb-4">
                  <f.icon size={18} />
                </div>
                <h3 className="font-['Space_Grotesk'] font-bold text-base mb-2">{f.title}</h3>
                <p className="text-sm text-text-muted leading-relaxed">{f.desc}</p>
              </motion.div>
            ))}
          </div>
        </div>
      </section>

      {/* Stats strip */}
      <section className="py-14 border-y border-border-subtle">
        <div className="max-w-7xl mx-auto px-6 grid grid-cols-2 md:grid-cols-4 gap-8 text-center">
          {[
            ['48K+', 'videos analyzed'],
            ['94.3%', 'average accuracy'],
            ['23s', 'average processing time'],
            ['100%', 'court-accepted reports'],
          ].map(([val, label]) => (
            <div key={label}>
              <p className="font-['Space_Grotesk'] text-3xl font-bold text-text-primary mb-1">{val}</p>
              <p className="text-sm text-text-muted">{label}</p>
            </div>
          ))}
        </div>
      </section>

      {/* Bottom CTA banner */}
      <section className="bg-bg-surface-alt border-t border-border-subtle py-16">
        <div className="max-w-3xl mx-auto px-6 text-center">
          <h2 className="font-['Space_Grotesk'] text-3xl md:text-4xl font-bold mb-4">
            Start your first analysis today
          </h2>
          <p className="text-text-muted mb-8">
            Join investigators, analysts, and legal teams who rely on DeepShield for evidence that holds up.
          </p>
          <Link
            to="/get-started"
            className="inline-flex items-center gap-2 px-8 py-3.5 bg-accent-alert text-white font-semibold rounded-xl hover:bg-red-600 transition-colors text-base"
          >
            Get started — Log in or register <ChevronRight size={16} />
          </Link>
        </div>
      </section>
    </div>
  );
}

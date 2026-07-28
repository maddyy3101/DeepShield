import { Link } from 'react-router-dom';
import { motion } from 'framer-motion';
import { Upload, GitBranch, Eye, Fingerprint, FileCheck, ChevronRight } from 'lucide-react';
import { useAuthStore } from '../../store/authStore';

const roadmapSteps = [
  { icon: Upload, label: 'Upload Evidence', desc: 'Submit video or photo evidence through an encrypted, chain-of-custody-preserving upload channel.' },
  { icon: GitBranch, label: 'Multi-Branch Analysis', desc: 'Parallel spatial, frequency/DCT, and temporal forensics run simultaneously across your media.' },
  { icon: Eye, label: 'Explainability Layer', desc: 'Grad-CAM heatmaps reveal exactly which pixels triggered the detection — no black-box verdict.' },
  { icon: Fingerprint, label: 'Manipulation Attribution', desc: 'Identifies the specific GAN architecture or face-swap technique used, enabling source attribution.' },
  { icon: FileCheck, label: 'Verdict & Report', desc: 'Structured analysis with confidence intervals and artifact evidence — ready for review.' },
];

const fadeUp = {
  hidden: { opacity: 0, y: 24 },
  visible: (i: number) => ({ opacity: 1, y: 0, transition: { delay: i * 0.1, duration: 0.45, ease: 'easeOut' } }),
};

export default function IndividualHome() {
  const { user } = useAuthStore();

  return (
    <div className="max-w-3xl mx-auto px-6 py-12">
      {/* Greeting */}
      <motion.div
        initial={{ opacity: 0, y: 16 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ duration: 0.4 }}
        className="mb-12"
      >
        <h1 className="font-['Space_Grotesk'] text-4xl font-bold text-text-primary mb-3">
          Welcome, {user?.name?.split(' ')[0] ?? 'Analyst'}.
        </h1>
        <p className="text-text-muted text-lg leading-relaxed max-w-xl">
          DeepShield's multi-branch forensics engine detects synthetic manipulation with explainable, evidence-grade results.
          Here's how a full analysis works from start to finish.
        </p>
      </motion.div>

      {/* In-app roadmap */}
      <div className="mb-14">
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
                className="relative pl-16 pb-10 last:pb-0"
              >
                <div className="absolute left-0 w-12 h-12 rounded-xl bg-bg-surface border border-border-subtle flex items-center justify-center text-accent-trust">
                  <step.icon size={20} />
                </div>
                <h3 className="font-['Space_Grotesk'] text-base font-bold mb-1">{step.label}</h3>
                <p className="text-text-muted text-sm leading-relaxed">{step.desc}</p>
              </motion.div>
            ))}
          </div>
        </div>
      </div>

      {/* CTA */}
      <motion.div
        initial={{ opacity: 0, y: 16 }}
        whileInView={{ opacity: 1, y: 0 }}
        viewport={{ once: true }}
        transition={{ duration: 0.4 }}
        className="p-8 rounded-2xl bg-bg-surface border border-border-subtle flex flex-col sm:flex-row items-center gap-6 justify-between"
      >
        <div>
          <h2 className="font-['Space_Grotesk'] text-xl font-bold mb-1">Ready to analyze media?</h2>
          <p className="text-text-muted text-sm">Upload a video or photo and get a full forensic breakdown in seconds.</p>
        </div>
        <Link
          to="/individual/analysis"
          className="flex-shrink-0 inline-flex items-center gap-2 px-6 py-3 bg-accent-trust text-bg-base font-semibold rounded-xl hover:opacity-90 transition-opacity text-sm whitespace-nowrap"
        >
          Start New Analysis <ChevronRight size={16} />
        </Link>
      </motion.div>
    </div>
  );
}

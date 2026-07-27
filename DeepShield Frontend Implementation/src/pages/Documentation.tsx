import { motion } from 'framer-motion';
import { BookOpen, Upload, Search, FileText, Shield } from 'lucide-react';

const sections = [
  {
    icon: Upload,
    title: 'Uploading Evidence',
    content: `DeepShield accepts MP4, AVI, MOV, MKV for video and JPG/PNG for photos. Files up to 2 GB. On upload, a SHA-256 hash is computed client-side and verified server-side — ensuring the file was not modified in transit. The hash is included in every report for chain-of-custody documentation.`,
  },
  {
    icon: Search,
    title: 'Running an Analysis',
    content: `After upload, click "Analyze". The analysis runs three parallel branches (spatial, frequency, temporal). Average processing time is 23 seconds for a 2-minute 1080p video. Results are stored permanently against your case ID and can be retrieved at any time.`,
  },
  {
    icon: FileText,
    title: 'Reading the Report',
    content: `The report shows a primary verdict (REAL / FAKE), a confidence percentage, and a breakdown by artifact type. Each artifact shows whether it was detected, at what confidence, and any machine remarks. The heatmap gallery shows the frames that contributed most to the verdict.`,
  },
  {
    icon: Shield,
    title: 'Court Use Guidelines',
    content: `DeepShield reports are structured to meet ISO/IEC 27037 digital evidence handling guidelines. Always pair the report with the original file hash, the chain-of-custody log, and expert witness testimony explaining the methodology. DeepShield does not provide expert witness services directly.`,
  },
];

export default function Documentation() {
  return (
    <div className="bg-bg-base text-text-primary pt-24 pb-20">
      <div className="max-w-4xl mx-auto px-6">
        <motion.div initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} transition={{ duration: 0.5 }} className="mb-14">
          <div className="flex items-center gap-3 mb-4">
            <BookOpen size={24} className="text-accent-trust" />
            <p className="text-xs uppercase tracking-widest text-accent-trust font-semibold">Documentation</p>
          </div>
          <h1 className="font-['Space_Grotesk'] text-4xl md:text-5xl font-bold mb-5">Platform guide</h1>
          <p className="text-text-muted text-lg">Everything you need to get from upload to court-ready report.</p>
        </motion.div>

        <div className="space-y-6">
          {sections.map((s, i) => (
            <motion.div
              key={s.title}
              initial={{ opacity: 0, y: 20 }}
              whileInView={{ opacity: 1, y: 0 }}
              viewport={{ once: true }}
              transition={{ delay: i * 0.08, duration: 0.45 }}
              className="p-7 rounded-xl bg-bg-surface border border-border-subtle"
            >
              <div className="flex items-center gap-3 mb-4">
                <div className="w-9 h-9 rounded-lg bg-bg-surface-alt border border-border-subtle flex items-center justify-center text-accent-trust">
                  <s.icon size={18} />
                </div>
                <h2 className="font-['Space_Grotesk'] font-bold text-lg">{s.title}</h2>
              </div>
              <p className="text-text-muted leading-relaxed text-sm">{s.content}</p>
            </motion.div>
          ))}
        </div>

        <div className="mt-10 p-6 rounded-xl bg-bg-surface-alt border border-border-subtle">
          <p className="text-sm text-text-muted">
            <strong className="text-text-primary">API documentation</strong> for enterprise integrations and SIEM connectors is available on request.{' '}
            <a href="mailto:api@deepshield.io" className="text-accent-trust hover:underline">Contact us</a>.
          </p>
        </div>
      </div>
    </div>
  );
}

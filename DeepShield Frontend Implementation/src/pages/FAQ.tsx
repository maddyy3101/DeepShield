import { useState } from 'react';
import { motion, AnimatePresence } from 'framer-motion';
import { ChevronDown, HelpCircle } from 'lucide-react';

const faqs = [
  { q: 'How accurate is DeepShield?', a: 'On our internal benchmark of 12,000 labeled videos (sourced from FaceForensics++, DFDC, and proprietary court evidence), DeepShield achieves 94.3% balanced accuracy. False positive rate is 3.1% — we bias toward caution.' },
  { q: 'Can I use a DeepShield report as court evidence?', a: 'Reports are structured to ISO/IEC 27037 standards and have been accepted in proceedings in 14 jurisdictions. However, courts require a qualified expert witness to present and interpret forensic reports. Contact your legal counsel.' },
  { q: 'What video formats are supported?', a: 'MP4, AVI, MOV, and MKV up to 2 GB. For photos: JPG and PNG. If you have evidence in another format (e.g. raw MTS, WebM), contact support for manual processing.' },
  { q: 'Is my evidence encrypted?', a: 'Yes. All uploads use TLS 1.3 in transit. Files are encrypted at rest using AES-256. Each file\'s SHA-256 hash is logged before and after storage, and no human analyst can access raw evidence files without an audit trail.' },
  { q: 'What is manipulation attribution and why does it matter?', a: 'Beyond real/fake, we identify the specific technique: FaceSwap, lip-sync, expression transfer, etc. Attribution matters in court because it narrows the pool of tools and actors who could have produced the manipulated media.' },
  { q: 'How long does analysis take?', a: 'Typically 15–35 seconds for a 2-minute 1080p video. Longer videos or high-resolution footage (4K) may take up to 3 minutes. You\'ll receive an in-platform notification when the report is ready.' },
  { q: 'Who can access my cases?', a: 'Only the user who uploaded the evidence and platform ADMIN users. ADMINs can see all cases for abuse monitoring but cannot modify reports. Audit logs record every access event.' },
  { q: 'Is there an API for bulk processing?', a: 'Yes, an enterprise REST API is available. Contact api@deepshield.io with your use case and expected volume.' },
];

function FaqItem({ q, a }: { q: string; a: string }) {
  const [open, setOpen] = useState(false);
  return (
    <div className="border border-border-subtle rounded-xl overflow-hidden">
      <button
        data-no-glow
        className="w-full flex items-center justify-between p-5 text-left hover:bg-bg-surface-alt transition-colors"
        onClick={() => setOpen(!open)}
      >
        <span className="font-medium text-text-primary pr-6 text-sm">{q}</span>
        <ChevronDown size={18} className={`text-text-muted flex-shrink-0 transition-transform duration-200 ${open ? 'rotate-180' : ''}`} />
      </button>
      <AnimatePresence>
        {open && (
          <motion.div
            initial={{ height: 0, opacity: 0 }}
            animate={{ height: 'auto', opacity: 1 }}
            exit={{ height: 0, opacity: 0 }}
            transition={{ duration: 0.2 }}
          >
            <div className="px-5 pb-5 text-sm text-text-muted leading-relaxed border-t border-border-subtle pt-4">
              {a}
            </div>
          </motion.div>
        )}
      </AnimatePresence>
    </div>
  );
}

export default function FAQ() {
  return (
    <div className="bg-bg-base text-text-primary pt-24 pb-20">
      <div className="max-w-3xl mx-auto px-6">
        <motion.div initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} transition={{ duration: 0.5 }} className="mb-12">
          <div className="flex items-center gap-3 mb-4">
            <HelpCircle size={22} className="text-accent-warn" />
            <p className="text-xs uppercase tracking-widest text-accent-warn font-semibold">FAQ</p>
          </div>
          <h1 className="font-['Space_Grotesk'] text-4xl md:text-5xl font-bold mb-5">Common questions</h1>
          <p className="text-text-muted text-lg">Everything investigators and legal teams typically ask before relying on DeepShield in a case.</p>
        </motion.div>
        <div className="space-y-3">
          {faqs.map((f, i) => (
            <motion.div key={i} initial={{ opacity: 0, y: 10 }} whileInView={{ opacity: 1, y: 0 }} viewport={{ once: true }} transition={{ delay: i * 0.04 }}>
              <FaqItem q={f.q} a={f.a} />
            </motion.div>
          ))}
        </div>
      </div>
    </div>
  );
}

import { useRef, useState } from 'react';
import type { AnalysisResponse } from '../types/api';
import { ReportImage, useReportImage } from './ReportImage';

export function HeatmapViewer({ analysisId, heatmaps, isPhoto = false, filterAccent = 'trust' }: {
  analysisId: string;
  isPhoto?: boolean;
  heatmaps: AnalysisResponse['heatmaps'];
  filterAccent?: 'alert' | 'trust';
}) {
  const [selected, setSelected] = useState(0);
  const [sliderX, setSliderX] = useState(50);
  const [mode, setMode] = useState<'original' | 'overlay' | 'split'>('overlay');
  const containerRef = useRef<HTMLDivElement>(null);

  const activeIndex = Math.min(selected, heatmaps.length - 1);
  const overlay = useReportImage(analysisId, activeIndex);
  const original = useReportImage(analysisId, mode !== 'overlay' ? activeIndex : -1, true);

  if (heatmaps.length === 0) return <p className="text-sm text-text-muted">No face heatmaps are available.</p>;
  const h = heatmaps[activeIndex];
  const label = isPhoto ? `Face ${h.frameNumber + 1}` : `Frame #${h.frameNumber}`;
  const showImage = (url: string | undefined, alt: string, className: string) => (
    url ? <img src={url} alt={alt} className={className} /> : null
  );
  const originalUrl = original?.url ?? (!isPhoto && original?.failed ? overlay?.url : undefined);
  const selectedFilterClass = filterAccent === 'alert' ? 'bg-accent-alert text-white' : 'bg-accent-trust text-bg-base';

  const handleSliderMove = (e: React.MouseEvent) => {
    if (!containerRef.current) return;
    const rect = containerRef.current.getBoundingClientRect();
    setSliderX(Math.max(10, Math.min(90, ((e.clientX - rect.left) / rect.width) * 100)));
  };

  return (
    <div>
      <div className="flex gap-2 mb-4">
        {(isPhoto ? ['original', 'overlay', 'split'] as const : ['overlay', 'split'] as const).map((m) => (
          <button key={m} data-glow={filterAccent} onClick={() => setMode(m)} className={`text-xs px-3 py-1 rounded-lg ${mode === m ? selectedFilterClass : 'bg-bg-surface border border-border-subtle text-text-muted'}`}>
            {m === 'original' ? 'Original' : m === 'overlay' ? 'Heatmap overlay' : 'Split slider'}
          </button>
        ))}
      </div>
      <div
        ref={containerRef}
        className="relative rounded-xl overflow-hidden aspect-video bg-bg-surface-alt cursor-ew-resize"
        onMouseMove={mode === 'split' ? handleSliderMove : undefined}
      >
        {mode === 'original' && showImage(originalUrl, `Original crop · ${label}`, 'w-full h-full object-contain')}
        {mode === 'overlay' && showImage(overlay?.url, `Grad-CAM heatmap · ${label}`, 'w-full h-full object-contain')}
        {mode === 'split' && (
          <>
            {showImage(overlay?.url, `Grad-CAM heatmap · ${label}`, 'absolute inset-0 w-full h-full object-contain')}
            <div className="absolute inset-0 overflow-hidden" style={{ clipPath: `inset(0 ${100 - sliderX}% 0 0)` }}>
               {showImage(originalUrl, `Original crop · ${label}`, 'w-full h-full object-contain')}
            </div>
            <div className="absolute top-0 bottom-0" style={{ left: `${sliderX}%`, width: 2, backgroundColor: '#E11D2E', transform: 'translateX(-50%)' }}>
              <div className="absolute top-1/2 left-1/2 -translate-x-1/2 -translate-y-1/2 w-6 h-6 rounded-full bg-accent-alert border-2 border-white" />
            </div>
          </>
        )}
        <div className="absolute top-3 left-3 bg-bg-base/80 backdrop-blur-sm text-xs px-2 py-1 rounded text-text-muted">
          {label}
        </div>
      </div>
      <p className="text-xs text-text-muted mt-2">Grad-CAM overlay generated from the face crop analysed by the DFDC classifier.</p>
      {isPhoto && ((mode !== 'original' && overlay?.failed) || (mode !== 'overlay' && original?.failed)) &&
        <p role="alert" className="text-sm text-accent-alert mt-2">Could not load the face image.</p>}
      {(!isPhoto || heatmaps.length > 1) && <div className="grid grid-cols-4 gap-2 mt-4">
        {heatmaps.map((hm, i) => (
          <button
            key={hm.frameNumber}
            data-no-glow
            aria-pressed={i === selected}
            onClick={() => setSelected(i)}
            className={`rounded-lg overflow-hidden aspect-video border-2 transition-colors ${i === selected ? 'border-accent-alert' : 'border-border-subtle hover:border-text-muted'}`}
          >
            <ReportImage analysisId={analysisId} index={i} alt={isPhoto ? `Face ${hm.frameNumber + 1}` : `Frame ${hm.frameNumber}`} className="w-full h-full object-cover" />
          </button>
        ))}
      </div>}
    </div>
  );
}

export function PhotoVerdict({ analysis }: { analysis: AnalysisResponse }) {
  return (
    <div className="text-text-muted text-sm leading-relaxed mb-4">
      <p>{analysis.prediction === 'FAKE'
        ? `The face classifier found signs of manipulation (${Math.round(analysis.confidence * 100)}% confidence).`
        : 'The face classifier found no signs of manipulation.'}</p>
      <p className="mt-2">This is a model estimate, not proof of authenticity.</p>
    </div>
  );
}

import { useState, useRef, useCallback } from 'react';
import { useNavigate } from 'react-router-dom';
import { Video, Image, Upload, CheckCircle2 } from 'lucide-react';
import { videosApi } from '../../api/client';

type Step = 'type' | 'upload' | 'analyzing';
type MediaType = 'video' | 'photo';

const analyzeMessages = [
  'Extracting frames…',
  'Running spatial analysis…',
  'Running frequency / DCT analysis…',
  'Running temporal consistency check…',
  'Generating Grad-CAM heatmaps…',
  'Computing manipulation attribution…',
  'Compiling forensic report…',
];

export default function IndividualAnalysis() {
  const navigate = useNavigate();
  const [step, setStep] = useState<Step>('type');
  const [mediaType, setMediaType] = useState<MediaType>('video');
  const [file, setFile] = useState<File | null>(null);
  const [uploadPct, setUploadPct] = useState(0);
  const [dragOver, setDragOver] = useState(false);
  const [analyzeIdx, setAnalyzeIdx] = useState(0);
  const [error, setError] = useState('');
  const fileRef = useRef<HTMLInputElement>(null);

  const accept = mediaType === 'video' ? '.mp4,.avi,.mov,.mkv,video/*' : '.jpg,.jpeg,.png,image/jpeg,image/png';

  const handleFile = (f: File) => { setFile(f); setError(''); };

  const handleDrop = useCallback((e: React.DragEvent) => {
    e.preventDefault();
    setDragOver(false);
    const f = e.dataTransfer.files[0];
    if (f) handleFile(f);
  }, []);

  const handleUploadAndAnalyze = async () => {
    if (!file) return;
    setStep('analyzing');
    setUploadPct(0);

    let msgIdx = 0;
    let progressPoll: number | undefined;
    const interval = setInterval(() => {
      msgIdx = (msgIdx + 1) % analyzeMessages.length;
      setAnalyzeIdx(msgIdx);
    }, 1800);

    try {
      const uploaded = await videosApi.upload(file, setUploadPct);
      const requestId = crypto.randomUUID();
      progressPoll = window.setInterval(async () => {
        try { setUploadPct((await videosApi.getInferenceProgress(requestId)).percent); } catch { /* request is starting */ }
      }, 500);
      const analysis = await videosApi.analyze(uploaded.id, requestId);
      clearInterval(interval);
      if (progressPoll) clearInterval(progressPoll);
      navigate(`/individual/reports/${analysis.videoId}`);
    } catch {
      clearInterval(interval);
      if (progressPoll) clearInterval(progressPoll);
      setError('Analysis failed. Please try again.');
      setStep('upload');
    }
  };

  return (
    <div className="max-w-3xl mx-auto px-6 py-10">
      <div className="mb-8">
        <h1 className="font-['Space_Grotesk'] text-3xl font-bold mb-1">New Analysis</h1>
        <p className="text-text-muted text-sm">Multi-branch deepfake forensics in under 30 seconds.</p>
      </div>

      <div className="flex items-center gap-3 mb-10">
        {(['Select type', 'Upload file', 'Analyze'] as const).map((label, i) => {
          const stepMap: Step[] = ['type', 'upload', 'analyzing'];
          const active = step === stepMap[i];
          const done = stepMap.indexOf(step) > i;
          return (
            <div key={label} className="flex items-center gap-2">
              <div className={`w-6 h-6 rounded-full flex items-center justify-center text-xs font-bold transition-colors ${done ? 'bg-accent-trust text-bg-base' : active ? 'bg-accent-trust text-bg-base' : 'bg-bg-surface-alt text-text-muted'}`}>
                {done ? <CheckCircle2 size={14} /> : i + 1}
              </div>
              <span className={`text-xs ${active ? 'text-text-primary' : 'text-text-muted'}`}>{label}</span>
              {i < 2 && <div className="w-8 h-px bg-border-subtle" />}
            </div>
          );
        })}
      </div>

      {step === 'type' && (
        <div className="grid sm:grid-cols-2 gap-5">
          {(['video', 'photo'] as const).map((t) => {
            const Icon = t === 'video' ? Video : Image;
            return (
              <button
                key={t}
                onClick={() => { setMediaType(t); setStep('upload'); }}
                className="group p-8 rounded-2xl border-2 border-border-subtle bg-bg-surface text-left transition-all hover:border-accent-trust hover:bg-accent-trust/5"
              >
                <Icon size={32} className="text-text-muted group-hover:text-accent-trust transition-colors" />
                <h3 className="font-['Space_Grotesk'] font-bold text-lg mt-4 mb-2">
                  Analyze {t === 'video' ? 'Video' : 'Photo'}
                </h3>
                <p className="text-sm text-text-muted">
                  {t === 'video' ? 'MP4, AVI, MOV, MKV — temporal + spatial + frequency analysis.' : 'JPG, PNG — spatial + frequency analysis with face region focus.'}
                </p>
              </button>
            );
          })}
        </div>
      )}

      {step === 'upload' && (
        <div>
          {error && <div className="mb-4 p-3 rounded-lg bg-red-950/40 border border-accent-alert/30 text-sm text-accent-alert">{error}</div>}
          <div
            onDragOver={(e) => { e.preventDefault(); setDragOver(true); }}
            onDragLeave={() => setDragOver(false)}
            onDrop={handleDrop}
            onClick={() => fileRef.current?.click()}
            className={`border-2 border-dashed rounded-2xl p-16 text-center cursor-pointer transition-colors ${dragOver ? 'border-accent-trust bg-accent-trust/5' : 'border-border-subtle bg-bg-surface hover:border-text-muted hover:bg-bg-surface-alt'}`}
          >
            <input ref={fileRef} type="file" accept={accept} className="hidden" onChange={(e) => { if (e.target.files?.[0]) handleFile(e.target.files[0]); }} />
            <Upload size={40} className={`${dragOver ? 'text-accent-trust' : 'text-text-muted'} mx-auto mb-4`} />
            {file ? (
              <>
                <p className="font-medium text-text-primary mb-1">{file.name}</p>
                <p className="text-sm text-text-muted">{(file.size / 1e6).toFixed(2)} MB · Click to change</p>
              </>
            ) : (
              <>
                <p className="font-medium text-text-primary mb-1">Drop file here or click to browse</p>
                <p className="text-sm text-text-muted">{mediaType === 'video' ? 'MP4, AVI, MOV, MKV — up to 2 GB' : 'JPG, PNG — up to 50 MB'}</p>
              </>
            )}
          </div>
          <div className="mt-6 flex gap-3">
            <button onClick={() => setStep('type')} className="px-5 py-2.5 border border-border-subtle rounded-xl text-sm text-text-muted hover:text-text-primary transition-colors">Back</button>
            <button
              disabled={!file}
              onClick={handleUploadAndAnalyze}
              className="flex-1 py-2.5 bg-accent-trust text-bg-base font-semibold rounded-xl hover:opacity-90 transition-opacity disabled:opacity-40 text-sm"
            >
              Upload & Analyze
            </button>
          </div>
        </div>
      )}

      {step === 'analyzing' && (
        <div className="text-center py-16">
          <div className="relative w-20 h-20 mx-auto mb-8">
            <div className="absolute inset-0 rounded-full border-2 border-border-subtle" />
            <div className="absolute inset-0 rounded-full border-2 border-t-accent-trust animate-spin" />
            <div className="absolute inset-3 rounded-full border border-dashed border-border-subtle animate-spin" style={{ animationDirection: 'reverse', animationDuration: '3s' }} />
          </div>
          <h2 className="font-['Space_Grotesk'] text-xl font-bold mb-2">Analyzing evidence…</h2>
          <p className="text-accent-trust text-sm font-medium mb-8">{analyzeMessages[analyzeIdx]}</p>
          <div className="max-w-xs mx-auto">
            <div className="h-1.5 bg-bg-surface-alt rounded-full overflow-hidden">
              <div className="h-full bg-accent-trust rounded-full transition-all duration-300" style={{ width: `${uploadPct}%` }} />
            </div>
            <p className="text-xs text-text-muted mt-2">{uploadPct < 100 ? `Uploading… ${uploadPct}%` : 'Running analysis…'}</p>
          </div>
        </div>
      )}
    </div>
  );
}

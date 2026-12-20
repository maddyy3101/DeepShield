import { useState, useRef } from 'react';
import { useNavigate } from 'react-router-dom';
import { Video, Image, Upload, CheckCircle2 } from 'lucide-react';
import { videosApi } from '../../api/client';
import { getErrorMessage } from '../../api/errorMessage';
import GlowTile from '../../components/GlowTile';
import StepTransition from '../../components/StepTransition';

import { photoValidationError, usePhotoPreview } from '../../hooks/usePhotoPreview';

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

export default function NewAnalysis() {
  const navigate = useNavigate();
  const [step, setStep] = useState<Step>('type');
  const [mediaType, setMediaType] = useState<MediaType>('video');
  const [file, setFile] = useState<File | null>(null);
  const [uploadPct, setUploadPct] = useState(0);
  const [dragOver, setDragOver] = useState(false);
  const [analyzeIdx, setAnalyzeIdx] = useState(0);
  const [error, setError] = useState('');
  const fileRef = useRef<HTMLInputElement>(null);
  const photoUploadId = useRef<string | null>(null);
  const [photoStage, setPhotoStage] = useState('');
  const isPhoto = mediaType === 'photo';
  const photoPreview = usePhotoPreview(isPhoto ? file : null);

  const accept = mediaType === 'video' ? '.mp4,.avi,.mov,.mkv,video/*' : '.jpg,.jpeg,.png,image/jpeg,image/png';

  const handleFile = (f: File) => {
    const validationError = isPhoto ? photoValidationError(f) : '';
    photoUploadId.current = null;
    setFile(validationError ? null : f);
    setError(validationError);
  };

  const handleDrop = (e: React.DragEvent) => {
    e.preventDefault();
    setDragOver(false);
    const f = e.dataTransfer.files[0];
    if (f) handleFile(f);
  };

  const selectMedia = (type: MediaType) => {
    if (type !== mediaType) {
      photoUploadId.current = null;
      setFile(null);
      setError('');
    }
    setMediaType(type);
    setStep('upload');
  };

  const handleUploadAndAnalyze = async () => {
    if (!file) return;
    setStep('analyzing');
    setUploadPct(0);
    setAnalyzeIdx(0);
    setPhotoStage('Uploading photo…');
    setError('');

    let msgIdx = 0;
    let progressPoll: number | undefined;
    const interval = isPhoto ? undefined : setInterval(() => {
      msgIdx = (msgIdx + 1) % analyzeMessages.length;
      setAnalyzeIdx(msgIdx);
    }, 1800);

    try {
      const uploadId = (isPhoto && photoUploadId.current) || (await videosApi.upload(file, setUploadPct)).id;
      if (isPhoto) {
        photoUploadId.current = uploadId;
        setPhotoStage('Detecting faces…');
      }
      const requestId = crypto.randomUUID();
      progressPoll = window.setInterval(async () => {
        try {
          const { percent, stage } = await videosApi.getInferenceProgress(uploadId, requestId);
          if (isPhoto && (percent < 30 || percent === 100)) return;
          setUploadPct(percent);
          if (isPhoto) setPhotoStage(`${stage}…`);
        } catch { /* request is starting */ }
      }, 500);
      const analysis = await videosApi.analyze(uploadId, requestId);
      clearInterval(interval);
      if (progressPoll) clearInterval(progressPoll);
      navigate(`/app/cases/${analysis.videoId}`);
    } catch (err) {
      clearInterval(interval);
      if (progressPoll) clearInterval(progressPoll);
      setError(getErrorMessage(err));
      setStep('upload');
    }
  };

  return (
    <div className="max-w-3xl mx-auto px-6 py-10">
      <div className="mb-8">
        <h1 className="font-['Space_Grotesk'] text-3xl font-bold mb-1">New Analysis</h1>
        <p className="text-text-muted text-sm">Upload a video or photo for deepfake analysis.</p>
      </div>

      {/* Step indicators */}
      <div className="flex items-center gap-3 mb-10">
        {['Select type', 'Upload file', 'Analyze'].map((label, i) => {
          const stepMap: Step[] = ['type', 'upload', 'analyzing'];
          const active = step === stepMap[i];
          const done = stepMap.indexOf(step) > i;
          return (
            <div key={label} className="flex items-center gap-2">
              <div className={`w-6 h-6 rounded-full flex items-center justify-center text-xs font-bold transition-colors ${done || active ? 'bg-accent-alert text-white' : 'bg-bg-surface-alt text-text-muted'}`}>
                {done ? <CheckCircle2 size={14} /> : i + 1}
              </div>
              <span className={`text-xs ${active ? 'text-text-primary' : 'text-text-muted'}`}>{label}</span>
              {i < 2 && <div className="w-8 h-px bg-border-subtle" />}
            </div>
          );
        })}
      </div>

      <StepTransition stepKey={step}>
        {step === 'type' && (
          <div className="grid sm:grid-cols-2 gap-5">
            {(['video', 'photo'] as const).map((t, index) => {
              const Icon = t === 'video' ? Video : Image;
              const selected = mediaType === t;
              return (
                <GlowTile
                  key={t}
                  accent="alert"
                  index={index}
                  onClick={() => selectMedia(t)}
                  className={`p-8 rounded-2xl border-2 text-left transition-colors hover:border-accent-alert ${selected ? 'border-accent-alert bg-accent-alert/5' : 'border-border-subtle bg-bg-surface hover:bg-bg-surface-alt'}`}
                >
                  <Icon size={32} className={selected ? 'text-accent-alert' : 'text-text-muted'} />
                  <h3 className="font-['Space_Grotesk'] font-bold text-lg mt-4 mb-2">
                    Analyze {t === 'video' ? 'Video' : 'Photo'}
                  </h3>
                  <p className="text-sm text-text-muted">
                    {t === 'video' ? 'MP4, AVI, MOV, MKV — temporal + spatial + frequency analysis.' : 'JPG, PNG: face-focused detector with a Grad-CAM heatmap.'}
                  </p>
                </GlowTile>
              );
            })}
          </div>
        )}

        {step === 'upload' && (
          <div>
            {error && <div role="alert" className="mb-4 p-3 rounded-lg bg-red-950/40 border border-accent-alert/30 text-sm text-accent-alert">{error}</div>}
            <div
              onDragOver={(e) => { e.preventDefault(); setDragOver(true); }}
              onDragLeave={() => setDragOver(false)}
              onDrop={handleDrop}
              onClick={() => fileRef.current?.click()}
              className={`border-2 border-dashed rounded-2xl p-16 text-center cursor-pointer transition-colors ${dragOver ? 'border-accent-alert bg-accent-alert/5' : 'border-border-subtle bg-bg-surface hover:border-text-muted hover:bg-bg-surface-alt'}`}
            >
              <input ref={fileRef} type="file" accept={accept} className="hidden" onChange={(e) => { if (e.target.files?.[0]) handleFile(e.target.files[0]); e.target.value = ''; }} />
              <Upload size={40} className={dragOver ? 'text-accent-alert mx-auto mb-4' : 'text-text-muted mx-auto mb-4'} />
              {file ? (
                <>
                  {photoPreview && <img src={photoPreview} alt="Selected photo" className="max-h-32 max-w-full object-contain mx-auto mb-3 rounded-lg" />}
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

            {file && (
              <div className="mt-3 p-4 rounded-xl bg-bg-surface border border-border-subtle">
                <div className="flex items-center gap-2 mb-1">
                  {mediaType === 'video' ? <Video size={14} className="text-text-muted" /> : <Image size={14} className="text-text-muted" />}
                  <span className="text-sm font-medium text-text-primary">{file.name}</span>
                  <span className="ml-auto text-xs text-text-muted">{(file.size / 1e6).toFixed(2)} MB</span>
                </div>
              </div>
            )}

            <div className="mt-6 flex gap-3">
              <button onClick={() => setStep('type')} className="px-5 py-2.5 border border-border-subtle rounded-xl text-sm text-text-muted hover:text-text-primary transition-colors">
                Back
              </button>
              <button
                disabled={!file}
                onClick={handleUploadAndAnalyze}
                className="flex-1 py-2.5 bg-accent-alert text-white font-semibold rounded-xl hover:bg-red-600 transition-colors disabled:opacity-40 text-sm"
              >
                {isPhoto && photoUploadId.current ? 'Retry analysis' : 'Upload & Analyze'}
              </button>
            </div>
          </div>
        )}

        {step === 'analyzing' && (
          <div className="text-center py-16">
            <div className="relative w-20 h-20 mx-auto mb-8">
              <div className="absolute inset-0 rounded-full border-2 border-border-subtle" />
              <div className="absolute inset-0 rounded-full border-2 border-transparent border-t-accent-alert motion-safe:animate-spin" />
              <div className="absolute inset-3 rounded-full border border-dashed border-border-subtle motion-safe:animate-spin" style={{ animationDirection: 'reverse', animationDuration: '3s' }} />
            </div>
            <h2 className="font-['Space_Grotesk'] text-xl font-bold mb-2">Analyzing evidence…</h2>
            <p className="text-accent-alert text-sm font-medium mb-8 h-5 transition-all">{isPhoto ? photoStage : analyzeMessages[analyzeIdx]}</p>
            <div className="max-w-xs mx-auto">
              <div className="h-1.5 bg-bg-surface-alt rounded-full overflow-hidden">
                <div
                  className="h-full bg-accent-alert rounded-full transition-all duration-300"
                  style={{ width: `${uploadPct}%` }}
                />
              </div>
              <p className="text-xs text-text-muted mt-2">{isPhoto ? `${uploadPct}%` : uploadPct < 100 ? `Uploading… ${uploadPct}%` : 'Running analysis…'}</p>
            </div>
          </div>
        )}
      </StepTransition>
    </div>
  );
}

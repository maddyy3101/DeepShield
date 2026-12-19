import { useEffect, useState } from 'react';
import { isAxiosError } from 'axios';
import { videosApi } from '../api/client';
import { getErrorMessage } from '../api/errorMessage';
import type { ArtifactResponse } from '../types/api';

const measurements = [
  { type: 'LIGHTING', name: 'Lighting', description: 'How far average face brightness is from midtone.' },
  { type: 'FACE_BLENDING', name: 'Face-edge contrast', description: 'Brightness changes around the estimated face boundary.' },
  { type: 'FREQUENCY', name: 'High-frequency detail', description: 'Amount of fine detail in the face crop.' },
];

type Props = {
  analysisId: string;
  videoId: string;
  artifacts: ArtifactResponse[];
  heatmapCount: number;
};

export function PhotoMetrics({ analysisId, videoId, artifacts, heatmapCount }: Props) {
  const [calculated, setCalculated] = useState<ArtifactResponse[] | null>(null);
  const [error, setError] = useState('');
  const [local, setLocal] = useState(false);
  const [attempt, setAttempt] = useState(0);
  const values = calculated ?? artifacts;
  const hasMetrics = measurements.every(({ type }) =>
    values.some((artifact) => artifact.type === type && artifact.confidence != null),
  );

  useEffect(() => {
    if (hasMetrics) return;

    const controller = new AbortController();
    videosApi.calculatePhotoMetrics(videoId, controller.signal).then(
      (result) => { if (!controller.signal.aborted) setCalculated(result); },
      async (reason: unknown) => {
        if (controller.signal.aborted) return;
        const status = isAxiosError(reason) ? reason.response?.status : undefined;
        const missingRoute = status === 404 && isAxiosError(reason) &&
          reason.response?.data?.message === 'API endpoint not found';
        if (missingRoute || status === 500 || status === 503) {
          try {
            const { measurePhotoCrops } = await import('../api/measurePhotoCrops');
            const result = await measurePhotoCrops(analysisId, heatmapCount, controller.signal);
            if (controller.signal.aborted) return;
            setCalculated(result);
            setLocal(true);
          } catch {
            if (!controller.signal.aborted) {
              setError('Could not measure the saved face crops. Try again when the analysis service is available.');
            }
          }
        } else {
          setError(getErrorMessage(reason));
        }
      },
    );
    return () => controller.abort();
  }, [analysisId, attempt, hasMetrics, heatmapCount, videoId]);

  return (
    <section className="mb-6 rounded-2xl bg-bg-surface border border-border-subtle p-5">
      <h2 className="font-['Space_Grotesk'] font-bold text-lg mb-2">Artifact breakdown</h2>
      {hasMetrics ? (
        <>
          <p className="text-sm text-text-muted mb-4">
            These visual measurements describe the analysed face crops. The classifier verdict is calculated separately.
          </p>
          <dl className="grid sm:grid-cols-3 gap-3">
            {measurements.map(({ type, name, description }) => {
              const score = values.find((artifact) => artifact.type === type)?.confidence;
              return (
                <div key={type} className="p-3 rounded-lg bg-bg-surface-alt">
                  <dt className="text-sm font-medium">{name}</dt>
                  <dd className="text-lg font-bold mt-1">{score == null ? 'Unavailable' : `${Math.round(score * 100)}%`}</dd>
                  <dd className="text-xs text-text-muted mt-1">{description}</dd>
                </div>
              );
            })}
          </dl>
          {local && <p className="text-xs text-text-muted mt-4">Calculated in this browser from the saved original crops. PDF scores are saved by the server.</p>}
          <p className="text-xs text-text-muted mt-4">Blink and head-pose changes require a video sequence.</p>
        </>
      ) : error ? (
        <div className="text-sm">
          <p role="alert" className="text-accent-alert">{error}</p>
          <button type="button" onClick={() => { setError(''); setAttempt((count) => count + 1); }} className="mt-2 underline">
            Retry measurements
          </button>
        </div>
      ) : <p role="status" className="text-sm text-text-muted">Calculating visual measurements…</p>}
    </section>
  );
}

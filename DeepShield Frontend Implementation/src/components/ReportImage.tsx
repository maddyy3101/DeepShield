import { useEffect, useState } from 'react';
import { reportsApi } from '../api/client';

type ImageState = { key: string; signal: AbortSignal; url?: string; failed?: boolean };

export function useReportImage(analysisId: string | undefined, index: number, original = false) {
  const key = `${analysisId}:${index}:${original}`;
  const [image, setImage] = useState<ImageState>();

  useEffect(() => {
    if (!analysisId || index < 0) return;
    const controller = new AbortController();
    let url: string | undefined;
    reportsApi.loadHeatmap(analysisId, index, original, controller.signal).then((blob) => {
      if (controller.signal.aborted) return;
      url = URL.createObjectURL(blob);
      setImage({ key, url, signal: controller.signal });
    }, () => {
      if (!controller.signal.aborted) setImage({ key, failed: true, signal: controller.signal });
    });
    return () => {
      controller.abort();
      if (url) URL.revokeObjectURL(url);
    };
  }, [analysisId, index, key, original]);

  return image?.key === key && !image.signal.aborted ? image : undefined;
}

export function ReportImage({ analysisId, index, alt, className }: {
  analysisId: string | undefined;
  index: number;
  alt: string;
  className: string;
}) {
  const image = useReportImage(analysisId, index);
  return image?.url ? <img src={image.url} alt={alt} className={className} /> : null;
}

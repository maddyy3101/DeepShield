import axios from 'axios';
import { useEffect, useRef, useState } from 'react';
import { reportsApi } from '../api/client';
import { getErrorMessage } from '../api/errorMessage';

type DownloadStatus = 'idle' | 'downloading' | 'done' | 'error';

const INVALID_PDF = 'The server did not return a PDF. Please try again.';

export function useReportDownload() {
  const [status, setStatus] = useState<DownloadStatus>('idle');
  const [error, setError] = useState('');
  const busy = useRef(false);

  useEffect(() => {
    if (status !== 'done') return;
    const timer = window.setTimeout(() => setStatus('idle'), 3500);
    return () => window.clearTimeout(timer);
  }, [status]);

  const download = async (analysisId: string) => {
    if (busy.current) return;
    busy.current = true;
    setStatus('downloading');
    setError('');
    try {
      const { blob, disposition } = await reportsApi.downloadPdf(analysisId);
      if (blob.size === 0 || (blob.type !== 'application/pdf' && await blob.slice(0, 5).text() !== '%PDF-')) {
        setError(INVALID_PDF);
        setStatus('error');
        return;
      }

      const filename = disposition?.match(/(?:^|;)\s*filename\s*=\s*(?:"([^"]+)"|([^;]+))/i);
      const provided = (filename?.[1] ?? filename?.[2])?.trim();
      const anchor = document.createElement('a');
      const url = URL.createObjectURL(blob);
      try {
        anchor.href = url;
        anchor.download = provided && /^[a-z0-9][a-z0-9._ -]*\.pdf$/i.test(provided)
          ? provided : `DeepShield-Report-${analysisId.slice(0, 8)}.pdf`;
        document.body.appendChild(anchor);
        anchor.click();
      } finally {
        anchor.remove();
        window.setTimeout(() => URL.revokeObjectURL(url), 1000);
      }
      setStatus('done');
    } catch (reason) {
      const response = axios.isAxiosError(reason) ? reason.response : undefined;
      const sessionExpired = response?.status === 401
        || (response?.status === 403 && typeof response.data?.message !== 'string');
      setError(sessionExpired ? 'Your session has expired. Please sign in again.' : getErrorMessage(reason));
      setStatus('error');
    } finally {
      busy.current = false;
    }
  };

  return { download, status, error };
}

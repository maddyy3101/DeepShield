import { useState, useEffect, useCallback } from 'react';
import { getErrorMessage } from '../api/errorMessage';

export interface UseApiQueryResult<T> {
  data: T | null;
  loading: boolean;
  error: string | null;
  reload: () => void;
}

export function useApiQuery<T>(fetcher: () => Promise<T>): UseApiQueryResult<T> {
  const [data, setData] = useState<T | null>(null);
  const [loading, setLoading] = useState<boolean>(true);
  const [error, setError] = useState<string | null>(null);

  const execute = useCallback(() => {
    setLoading(true);
    setError(null);
    fetcher()
      .then((res) => {
        setData(res);
        setLoading(false);
      })
      .catch((err) => {
        setError(getErrorMessage(err));
        setData(null);
        setLoading(false);
      });
  }, [fetcher]);

  useEffect(() => {
    execute();
  }, [execute]);

  return { data, loading, error, reload: execute };
}

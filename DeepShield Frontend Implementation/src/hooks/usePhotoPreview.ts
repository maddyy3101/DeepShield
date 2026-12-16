import { useEffect, useState } from 'react';

export function photoValidationError(file: File): string {
  const expectedType = /\.png$/i.test(file.name) ? 'image/png'
    : /\.jpe?g$/i.test(file.name) ? 'image/jpeg' : '';
  if (!expectedType || (file.type && file.type !== expectedType)) {
    return 'Choose a JPG or PNG photo.';
  }
  if (file.size > 50 * 1024 * 1024) {
    return 'Photo must be 50 MB or smaller.';
  }
  return '';
}

export function usePhotoPreview(file: File | null) {
  const [preview, setPreview] = useState<{ file: File; url: string } | null>(null);
  useEffect(() => {
    if (!file) return;
    const url = URL.createObjectURL(file);
    setPreview({ file, url });
    return () => URL.revokeObjectURL(url);
  }, [file]);
  return preview?.file === file ? preview.url : null;
}

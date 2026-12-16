export const inferenceImageUrl = (path: string) => path.startsWith('http')
  ? path
  : `${import.meta.env.VITE_INFERENCE_URL ?? 'http://localhost:8000'}/${path.replace(/^\//, '')}`;
export const originalImageUrl = (path: string) => inferenceImageUrl(path.replace(/\.png(?=($|\?))/, '_original.png'));

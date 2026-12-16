import { Image, Video } from 'lucide-react';
import type { VideoResponse } from '../types/api';

export function MediaFilename({ media }: { media: VideoResponse }) {
  const isPhoto = media.mediaType === 'IMAGE';
  const Icon = isPhoto ? Image : Video;
  return (
    <span className="flex items-center gap-2 min-w-0">
      <Icon size={14} className="shrink-0 text-text-muted" aria-label={isPhoto ? 'Photo' : 'Video'} />
      <span className="truncate">{media.originalFileName}</span>
    </span>
  );
}

import type { ArtifactResponse, HeatmapResponse } from '../types/api';
import { originalImageUrl } from './heatmapImages';

const SIZE = 224;
const BLOCK_SIZE = 8;
const LOW_FREQUENCIES = 3;
const DCT = Array.from({ length: BLOCK_SIZE }, (_, frequency) =>
  Array.from({ length: BLOCK_SIZE }, (_, position) =>
    Math.cos(Math.PI / BLOCK_SIZE * (position + 0.5) * frequency) *
    Math.sqrt((frequency === 0 ? 1 : 2) / BLOCK_SIZE),
  ),
);

function highFrequencyEnergy(gray: Float64Array) {
  let energy = 0;
  const rows = new Float64Array(BLOCK_SIZE * BLOCK_SIZE);
  for (let y = 0; y < SIZE; y += BLOCK_SIZE) {
    for (let x = 0; x < SIZE; x += BLOCK_SIZE) {
      for (let row = 0; row < BLOCK_SIZE; row++) {
        for (let u = 0; u < BLOCK_SIZE; u++) {
          let coefficient = 0;
          for (let col = 0; col < BLOCK_SIZE; col++) {
            coefficient += gray[(y + row) * SIZE + x + col] * DCT[u][col];
          }
          rows[row * BLOCK_SIZE + u] = coefficient;
        }
      }
      for (let v = 0; v < BLOCK_SIZE; v++) {
        for (let u = 0; u < BLOCK_SIZE; u++) {
          if (v < LOW_FREQUENCIES && u < LOW_FREQUENCIES) continue;
          let coefficient = 0;
          for (let row = 0; row < BLOCK_SIZE; row++) {
            coefficient += rows[row * BLOCK_SIZE + u] * DCT[v][row];
          }
          energy += Math.abs(coefficient);
        }
      }
    }
  }
  const count = (SIZE / BLOCK_SIZE) ** 2 * (BLOCK_SIZE ** 2 - LOW_FREQUENCIES ** 2);
  return energy / count;
}

async function measureCrop(heatmap: HeatmapResponse, signal: AbortSignal) {
  const response = await fetch(originalImageUrl(heatmap.imagePath), { signal });
  if (!response.ok) throw new Error('An original face crop is missing from this report.');

  const bitmap = await createImageBitmap(await response.blob());
  const canvas = document.createElement('canvas');
  canvas.width = SIZE;
  canvas.height = SIZE;
  const context = canvas.getContext('2d');
  try {
    if (!context) throw new Error('This browser could not read the face crop.');
    context.drawImage(bitmap, 0, 0, SIZE, SIZE);
  } finally {
    bitmap.close();
  }

  const { data } = context.getImageData(0, 0, SIZE, SIZE);
  const luma = new Float64Array(SIZE * SIZE);
  const normalizedGray = new Float64Array(luma.length);
  let totalLuma = 0;
  for (let index = 0; index < luma.length; index++) {
    const red = data[index * 4] / 255;
    const green = data[index * 4 + 1] / 255;
    const blue = data[index * 4 + 2] / 255;
    luma[index] = 0.2126 * red + 0.7152 * green + 0.0722 * blue;
    totalLuma += luma[index];
    // Match the input normalization and grayscale weights in the inference service.
    normalizedGray[index] = 0.299 * (red - 0.485) / 0.229 +
      0.587 * (green - 0.456) / 0.224 + 0.114 * (blue - 0.406) / 0.225;
  }

  // Measure across the estimated boundary of the face inside the padded crop.
  const start = 32;
  const end = SIZE - start;
  let edgeContrast = 0;
  for (let offset = start; offset < end; offset++) {
    edgeContrast += Math.abs(luma[offset * SIZE + start] - luma[offset * SIZE + start - 1]);
    edgeContrast += Math.abs(luma[offset * SIZE + end] - luma[offset * SIZE + end - 1]);
    edgeContrast += Math.abs(luma[start * SIZE + offset] - luma[(start - 1) * SIZE + offset]);
    edgeContrast += Math.abs(luma[end * SIZE + offset] - luma[(end - 1) * SIZE + offset]);
  }

  return {
    LIGHTING: Math.abs(totalLuma / luma.length - 0.5) * 2,
    FACE_BLENDING: edgeContrast / (4 * (end - start)),
    FREQUENCY: highFrequencyEnergy(normalizedGray) / 0.12,
  };
}

export async function measurePhotoCrops(heatmaps: HeatmapResponse[], signal: AbortSignal): Promise<ArtifactResponse[]> {
  if (!heatmaps.length) throw new Error('This report has no original face crops to measure.');
  const crops = await Promise.all(heatmaps.map((heatmap) => measureCrop(heatmap, signal)));
  const types = ['LIGHTING', 'FACE_BLENDING', 'FREQUENCY'] as const;
  return types.map((type) => {
    const confidence = Math.min(1, crops.reduce((sum, crop) => sum + crop[type], 0) / crops.length);
    return { type, confidence, detected: confidence >= 0.5, remarks: 'Measured from the saved original face crops.' };
  });
}

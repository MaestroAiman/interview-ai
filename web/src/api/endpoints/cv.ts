import { api } from '../client';
import type { CvAnalysis } from '../types';

/** POST multipart ; l'analyse par l'IA peut dépasser 2 minutes. */
export function analyzeCv(file: File) {
  const body = new FormData();
  body.append('file', file);
  return api<CvAnalysis>('/cv/analyze', { method: 'POST', body });
}

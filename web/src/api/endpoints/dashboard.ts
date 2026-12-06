import { api } from '../client';
import type { Progress, UserDashboard } from '../types';

/** Fuseau du navigateur, pour la série de jours (W1). */
export const browserTimeZone = (): string => Intl.DateTimeFormat().resolvedOptions().timeZone;

export const getDashboard = (tz = browserTimeZone()) =>
  api<UserDashboard>(`/dashboard?tz=${encodeURIComponent(tz)}`);

export const getProgress = () => api<Progress>('/progress');

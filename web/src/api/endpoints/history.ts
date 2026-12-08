import { api } from '../client';
import type { HistoryDetails, HistoryPage } from '../types';

/** Taille de page de l'historique (écart E8). */
export const HISTORY_PAGE_SIZE = 20;

export const getHistory = (page: number, size = HISTORY_PAGE_SIZE) =>
  api<HistoryPage>(`/history?page=${page}&size=${size}`);

export const getSessionDetails = (sessionId: string) =>
  api<HistoryDetails>(`/history/${encodeURIComponent(sessionId)}/details`);

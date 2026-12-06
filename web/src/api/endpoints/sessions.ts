import { api } from '../client';
import type {
  AnswerFeedbackResponse,
  InterviewSession,
  SessionStateResponse,
  StartSessionRequest,
  StartSessionResponse,
  SubmitAnswerRequest,
} from '../types';

// Parcours adaptatif (écart E1, comme Android).
export const startSession = (request: StartSessionRequest) =>
  api<StartSessionResponse>('/sessions/start', { method: 'POST', json: request });

export const getSessionState = (sessionId: string, signal?: AbortSignal) =>
  api<SessionStateResponse>(`/sessions/${encodeURIComponent(sessionId)}`, { signal });

export const submitAnswer = (sessionId: string, request: SubmitAnswerRequest, signal?: AbortSignal) =>
  api<AnswerFeedbackResponse>(`/sessions/${encodeURIComponent(sessionId)}/answer`, {
    method: 'POST',
    json: request,
    signal,
  });

export const endSession = (sessionId: string) =>
  api<InterviewSession>(`/sessions/${encodeURIComponent(sessionId)}/end`, { method: 'POST' });

// Client HTTP (§7.8) : même origine, cookie HttpOnly, en-tête anti-CSRF exigé par le backend (ADR-08).
import type { AiProvider } from './types';

export const API_BASE: string = import.meta.env.VITE_API_BASE ?? '/interview-ai/api';

/** Événement émis sur window quand une requête authentifiée reçoit 401 (session expirée). */
export const UNAUTHORIZED_EVENT = 'interview-ai:unauthorized';

const AI_PROVIDER_KEY = 'interview-ai.ai-provider';

export interface ErrorBody {
  error?: string;
  message?: string;
}

export class ApiError extends Error {
  readonly status: number;
  readonly body?: ErrorBody;

  constructor(status: number, body?: ErrorBody, fallback?: string) {
    super(body?.error ?? body?.message ?? fallback ?? `HTTP ${status}`);
    this.name = 'ApiError';
    this.status = status;
    this.body = body;
  }
}

export interface ApiInit extends Omit<RequestInit, 'body'> {
  /** Corps sérialisé en JSON (Content-Type posé automatiquement). */
  json?: unknown;
  /** Corps brut (FormData pour l'upload de CV). */
  body?: BodyInit;
  /** Ne pas émettre UNAUTHORIZED_EVENT sur 401 (connexion, sonde de session). */
  silent401?: boolean;
}

export function getAiProvider(): AiProvider | null {
  const value = localStorage.getItem(AI_PROVIDER_KEY);
  return value === 'ollama' || value === 'claude' ? value : null;
}

export function setAiProvider(provider: AiProvider | null): void {
  if (provider) localStorage.setItem(AI_PROVIDER_KEY, provider);
  else localStorage.removeItem(AI_PROVIDER_KEY);
}

async function readBody(response: Response): Promise<unknown> {
  if (response.status === 204 || response.headers.get('Content-Length') === '0') return undefined;
  const text = await response.text();
  if (!text) return undefined;
  const type = response.headers.get('Content-Type') ?? '';
  if (type.includes('json')) {
    try {
      return JSON.parse(text);
    } catch {
      return text;
    }
  }
  return text;
}

export async function api<T>(path: string, init: ApiInit = {}): Promise<T> {
  const { json, silent401, headers: extra, body, ...rest } = init;
  const headers = new Headers(extra);
  headers.set('X-Requested-With', 'XMLHttpRequest');
  if (!headers.has('Accept')) headers.set('Accept', 'application/json');
  const provider = getAiProvider();
  if (provider) headers.set('X-AI-Provider', provider);
  if (json !== undefined) headers.set('Content-Type', 'application/json');

  const response = await fetch(`${API_BASE}${path}`, {
    ...rest,
    headers,
    credentials: 'include',
    body: json !== undefined ? JSON.stringify(json) : body,
  });
  const payload = await readBody(response);

  if (!response.ok) {
    if (response.status === 401 && !silent401) window.dispatchEvent(new Event(UNAUTHORIZED_EVENT));
    const errorBody = typeof payload === 'object' && payload !== null ? (payload as ErrorBody) : undefined;
    throw new ApiError(response.status, errorBody, typeof payload === 'string' ? payload : undefined);
  }
  return payload as T;
}

import { api } from '../client';
import type { AuthResponse, LoginRequest, RegisterRequest } from '../types';

// Connexion : le serveur pose le cookie HttpOnly ; le jeton du corps sert à Android, pas au web.
export const login = (request: LoginRequest) =>
  api<AuthResponse>('/auth/login', { method: 'POST', json: request, silent401: true });

export const register = (request: RegisterRequest) =>
  api<AuthResponse>('/auth/register', { method: 'POST', json: request, silent401: true });

export const logout = () => api<undefined>('/auth/logout', { method: 'POST', silent401: true });

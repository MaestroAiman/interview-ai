import { api } from '../client';
import type { MessageResponse, ProfileResponse, UpdateProfileRequest } from '../types';

/** Sonde de session : un 401 signifie simplement « non connecté ». */
export const getProfile = () => api<ProfileResponse>('/profile', { silent401: true });

export const updateProfile = (request: UpdateProfileRequest) =>
  api<MessageResponse>('/profile', { method: 'PUT', json: request });

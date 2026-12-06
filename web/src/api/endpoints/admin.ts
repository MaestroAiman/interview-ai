import { api } from '../client';
import type { AdminDashboard, AdminUserCreateRequest, AdminUserUpdateRequest, UserAdmin } from '../types';

export const getAdminDashboard = () => api<AdminDashboard>('/admin/dashboard');

export const deleteSession = (sessionId: string) =>
  api<undefined>(`/admin/sessions/${encodeURIComponent(sessionId)}`, { method: 'DELETE' });

export const listUsers = () => api<UserAdmin[]>('/admin/users');

export const createUser = (request: AdminUserCreateRequest) =>
  api<UserAdmin>('/admin/users', { method: 'POST', json: request });

export const updateUser = (userId: string, request: AdminUserUpdateRequest) =>
  api<undefined>(`/admin/users/${encodeURIComponent(userId)}`, { method: 'PUT', json: request });

export const deleteUser = (userId: string) =>
  api<undefined>(`/admin/users/${encodeURIComponent(userId)}`, { method: 'DELETE' });

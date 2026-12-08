import { useQuery, type QueryClient } from '@tanstack/react-query';
import { ApiError } from '../api/client';
import { getProfile } from '../api/endpoints/profile';
import type { ProfileResponse } from '../api/types';

/** Clé de la session courante (§7.4). */
export const ME_KEY = ['me'] as const;

export type CurrentUser = ProfileResponse;

/** GET /api/profile ; 401 → null (non connecté), toute autre erreur remonte. */
async function fetchCurrentUser(): Promise<CurrentUser | null> {
  try {
    return await getProfile();
  } catch (error) {
    if (error instanceof ApiError && error.status === 401) return null;
    throw error;
  }
}

export function useCurrentUser() {
  const query = useQuery({ queryKey: ME_KEY, queryFn: fetchCurrentUser, staleTime: Infinity, retry: false });
  return { user: query.data ?? null, isLoading: query.isPending, error: query.error };
}

/** Oublie toutes les données de l'utilisateur et le marque déconnecté. */
export function forgetSession(queryClient: QueryClient): void {
  // La requête ['me'] est mise à jour sur place (et non supprimée) pour que les gardes abonnées
  // voient le passage à null et redirigent vers /login.
  queryClient.setQueryData(ME_KEY, null);
  queryClient.removeQueries({ predicate: (query) => query.queryKey[0] !== ME_KEY[0] });
}

export const isAdmin = (user: CurrentUser | null): boolean => user?.role === 'ADMIN';

import { useEffect, type ReactNode } from 'react';
import { useQueryClient } from '@tanstack/react-query';
import { UNAUTHORIZED_EVENT } from '../api/client';
import { forgetSession } from './currentUser';

/**
 * Intercepteur global (§7.4) : un 401 sur une requête authentifiée vide le cache ; les gardes
 * renvoient alors vers /login puisque l'utilisateur courant devient null.
 */
export function AuthProvider({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient();
  useEffect(() => {
    const onUnauthorized = () => forgetSession(queryClient);
    window.addEventListener(UNAUTHORIZED_EVENT, onUnauthorized);
    return () => window.removeEventListener(UNAUTHORIZED_EVENT, onUnauthorized);
  }, [queryClient]);
  return children;
}

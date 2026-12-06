import { useQueryClient } from '@tanstack/react-query';
import { useNavigate } from 'react-router';
import { logout } from '../api/endpoints/auth';
import { forgetSession } from './currentUser';

/** POST /api/auth/logout, vidage du cache puis /login (§7.4), même si l'appel échoue. */
export function useLogout() {
  const queryClient = useQueryClient();
  const navigate = useNavigate();
  return async () => {
    try {
      await logout();
    } finally {
      forgetSession(queryClient);
      await navigate('/login', { replace: true });
    }
  };
}

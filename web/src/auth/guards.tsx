import { Navigate, Outlet, useLocation } from 'react-router';
import { Spinner } from '../components/ui/Spinner';
import { isAdmin, useCurrentUser } from './currentUser';

function FullPageSpinner() {
  return (
    <div className="page-loading">
      <Spinner label="Loading" />
    </div>
  );
}

/** Pages connectées ; sinon /login (équivalent de AuthFilter). */
export function RequireAuth() {
  const { user, isLoading } = useCurrentUser();
  const location = useLocation();
  if (isLoading) return <FullPageSpinner />;
  if (!user) return <Navigate to="/login" replace state={{ from: location }} />;
  return <Outlet />;
}

/** Pages d'administration ; un non-admin est renvoyé vers /dashboard, comme AuthFilter. */
export function RequireAdmin() {
  const { user } = useCurrentUser();
  if (!isAdmin(user)) return <Navigate to="/dashboard" replace />;
  return <Outlet />;
}

/** /login et /register : un utilisateur déjà connecté va sur /dashboard. */
export function RedirectIfAuthenticated() {
  const { user, isLoading } = useCurrentUser();
  if (isLoading) return <FullPageSpinner />;
  if (user) return <Navigate to="/dashboard" replace />;
  return <Outlet />;
}

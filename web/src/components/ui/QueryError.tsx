import { ApiError } from '../../api/client';

/** Erreur de chargement d'une page : message du serveur dans un .alert-error. */
export function QueryError({ error, prefix }: { error: unknown; prefix?: string }) {
  const message = error instanceof ApiError ? error.message : 'Network error. Please try again.';
  return (
    <div className="alert-error" role="alert">
      {prefix ? `${prefix}${message}` : message}
    </div>
  );
}

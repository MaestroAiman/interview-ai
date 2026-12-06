import { ApiError } from '../../api/client';

/** Message à afficher : le champ `error` du serveur (« Invalid credentials »…), sinon un message générique. */
export const errorMessage = (error: unknown, fallback: string): string =>
  error instanceof ApiError ? error.message : fallback;

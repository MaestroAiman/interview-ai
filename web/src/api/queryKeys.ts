/** Clés TanStack Query partagées (invalidation après une écriture). */
export const queryKeys = {
  dashboard: ['dashboard'] as const,
  progress: ['progress'] as const,
  history: (page: number) => ['history', page] as const,
  historyAll: ['history'] as const,
  details: (sessionId: string) => ['details', sessionId] as const,
  session: (sessionId: string) => ['session', sessionId] as const,
  adminDashboard: ['admin', 'dashboard'] as const,
  adminUsers: ['admin', 'users'] as const,
};

import type { ReactNode } from 'react';
import { Navigate, type RouteObject } from 'react-router';
import { RedirectIfAuthenticated, RequireAdmin, RequireAuth } from './auth/guards';
import { AppLayout } from './components/layout/AppLayout';
import { AuthLayout } from './components/layout/AuthLayout';
import { LoginPage } from './features/auth/LoginPage';
import { RegisterPage } from './features/auth/RegisterPage';
import { AdminDashboardPage } from './features/admin/AdminDashboardPage';
import { AdminUsersPage } from './features/admin/AdminUsersPage';
import { DashboardPage } from './features/dashboard/DashboardPage';
import { HistoryPage } from './features/history/HistoryPage';
import { ProfilePage } from './features/profile/ProfilePage';
import { ProgressPage } from './features/progress/ProgressPage';
import { ResultsPage } from './features/results/ResultsPage';
import { SessionPage } from './features/session/SessionPage';
import { SetupPage } from './features/setup/SetupPage';
import { ErrorPage } from './pages/ErrorPage';

const page = (path: string, title: string, element: ReactNode): RouteObject => ({
  path,
  handle: { title },
  element,
});
const app = (title: string) => `${title} — InterviewAI`;

/** Routes de la SPA (§7.3) ; titres d'onglet repris des vues JSF. */
export const routes: RouteObject[] = [
  {
    errorElement: <ErrorPage />,
    children: [
      {
        element: <AuthLayout />,
        children: [
          {
            element: <RedirectIfAuthenticated />,
            children: [{ path: '/login', handle: { title: 'Login — InterviewAI' }, element: <LoginPage /> }],
          },
          { path: '/register', handle: { title: 'Register — InterviewAI' }, element: <RegisterPage /> },
        ],
      },
      { path: '/', element: <Navigate to="/dashboard" replace /> },
      {
        element: <RequireAuth />,
        children: [
          {
            element: <AppLayout />,
            children: [
              page('/dashboard', app('Dashboard'), <DashboardPage />),
              page('/setup', app('Setup Interview'), <SetupPage />),
              page('/session/:sessionId', app('Interview Session'), <SessionPage />),
              page('/results/:sessionId', app('Results'), <ResultsPage />),
              page('/history', app('History'), <HistoryPage />),
              page('/progress', app('Progress'), <ProgressPage />),
              page('/profile', app('Profile'), <ProfilePage />),
              {
                element: <RequireAdmin />,
                children: [
                  page('/admin/dashboard', app('Admin Dashboard'), <AdminDashboardPage />),
                  page('/admin/users', app('Admin — Users'), <AdminUsersPage />),
                ],
              },
            ],
          },
        ],
      },
      { path: '*', element: <ErrorPage /> },
    ],
  },
];

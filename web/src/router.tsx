import { Navigate, type RouteObject } from 'react-router';
import { RedirectIfAuthenticated, RequireAdmin, RequireAuth } from './auth/guards';
import { AppLayout } from './components/layout/AppLayout';
import { AuthLayout } from './components/layout/AuthLayout';
import { LoginPage } from './features/auth/LoginPage';
import { RegisterPage } from './features/auth/RegisterPage';
import { ErrorPage } from './pages/ErrorPage';
import { PendingPage } from './pages/PendingPage';

const page = (path: string, title: string, heading: string): RouteObject => ({
  path,
  handle: { title: `${title} — InterviewAI` },
  element: <PendingPage title={heading} />,
});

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
              page('/dashboard', 'Dashboard', 'Dashboard'),
              page('/setup', 'Setup Interview', 'Setup Interview'),
              page('/session/:sessionId', 'Interview Session', 'Interview Session'),
              page('/results/:sessionId', 'Results', 'Results'),
              page('/history', 'History', 'History'),
              page('/progress', 'Progress', 'Progress'),
              page('/profile', 'Profile', 'Profile'),
              {
                element: <RequireAdmin />,
                children: [
                  page('/admin/dashboard', 'Admin Dashboard', 'Admin Dashboard'),
                  page('/admin/users', 'Admin — Users', 'Users'),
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

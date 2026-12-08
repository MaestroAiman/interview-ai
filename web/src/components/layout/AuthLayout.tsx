import type { ReactNode } from 'react';
import { Outlet } from 'react-router';
import { useDocumentTitle } from './useDocumentTitle';

/** Fond des pages d'authentification (body.auth-page du legacy). */
export function AuthPage({ children }: { children: ReactNode }) {
  return <div className="auth-page">{children}</div>;
}

/** Carte « glass » à faisceaux de login.xhtml et register.xhtml, avec le pied de page. */
export function AuthCard({ children }: { children: ReactNode }) {
  return (
    <>
      <div className="auth-container">
        <div className="auth-card-glass">
          <div className="beam beam-t" />
          <div className="beam beam-r" />
          <div className="beam beam-b" />
          <div className="beam beam-l" />
          <div className="auth-card-content">{children}</div>
        </div>
      </div>
      <div className="auth-page-footer">InterviewAI · 2026</div>
    </>
  );
}

/** Mise en page des routes /login et /register. */
export function AuthLayout() {
  useDocumentTitle();
  return (
    <AuthPage>
      <Outlet />
    </AuthPage>
  );
}

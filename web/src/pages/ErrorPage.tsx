import { Link } from 'react-router';
import { useCurrentUser } from '../auth/currentUser';
import { AuthPage } from '../components/layout/AuthLayout';
import { Icon } from '../components/ui/Icon';
import { useEffect } from 'react';

/** Copie de error.xhtml : sert aux routes inconnues et aux erreurs de rendu. */
export function ErrorPage() {
  const { user } = useCurrentUser();
  useEffect(() => {
    document.title = 'Error — InterviewAI';
  }, []);
  return (
    <AuthPage>
      <div className="auth-container">
        <div className="auth-card card-dark text-center">
          <Icon name="exclamation-triangle" className="error-icon" />
          <h1 className="auth-title mt-3">Something went wrong</h1>
          <p className="auth-subtitle">An error occurred while processing your request.</p>
          <Link to={user ? '/dashboard' : '/login'} className="btn-primary-custom mt-3">
            <Icon name="house-door" /> Go Home
          </Link>
        </div>
      </div>
    </AuthPage>
  );
}

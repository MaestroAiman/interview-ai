import { useState, type FormEvent } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router';
import { useQueryClient } from '@tanstack/react-query';
import { login } from '../../api/endpoints/auth';
import { ME_KEY } from '../../auth/currentUser';
import logoWordmark from '../../assets/logo-wordmark.png';
import { AuthCard } from '../../components/layout/AuthLayout';
import { errorMessage } from './errorMessage';
import { PasswordField } from './PasswordField';
import { TextField } from './TextField';

/** Copie de login.xhtml (§7.4) : le serveur pose le cookie, on recharge la session puis /dashboard. */
export function LoginPage() {
  const [params] = useSearchParams();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [pending, setPending] = useState(false);

  const submit = async (event: FormEvent) => {
    event.preventDefault();
    setPending(true);
    setError(null);
    try {
      await login({ email, password });
      await queryClient.invalidateQueries({ queryKey: ME_KEY });
      await navigate('/dashboard', { replace: true });
    } catch (e) {
      setError(errorMessage(e, 'Login failed'));
      setPending(false);
    }
  };

  return (
    <AuthCard>
      <div className="auth-logo">
        <img src={logoWordmark} alt="InterviewAI" className="auth-logo-img" />
      </div>
      <h1 className="auth-title">Welcome back</h1>
      <p className="auth-subtitle">Sign in to continue your practice</p>

      {error && (
        <div className="alert-error" role="alert">
          {error}
        </div>
      )}
      {params.has('registered') && <div className="alert-success">Account created! Please sign in.</div>}

      <form id="loginForm" onSubmit={(e) => void submit(e)}>
        <div className="form-group">
          <label className="form-label-custom" htmlFor="email">
            Email
          </label>
          <TextField
            id="email"
            icon="envelope"
            type="email"
            value={email}
            onChange={setEmail}
            placeholder="you@example.com"
            autoComplete="email"
          />
        </div>
        <div className="form-group">
          <label className="form-label-custom" htmlFor="password">
            Password
          </label>
          <PasswordField
            id="password"
            value={password}
            onChange={setPassword}
            placeholder="••••••••"
            autoComplete="current-password"
          />
          <div className="field-row-end">
            {/* Lien mort du legacy, conservé pour la parité visuelle. */}
            {/* eslint-disable-next-line jsx-a11y/anchor-is-valid */}
            <a href="#">Forgot password?</a>
          </div>
        </div>
        <button type="submit" className="btn-light-custom mt-2" disabled={pending}>
          Sign In
        </button>
      </form>

      <div className="auth-footer mt-3">
        Don&apos;t have an account?
        <Link to="/register"> Create one</Link>
      </div>
    </AuthCard>
  );
}

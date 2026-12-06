import { useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router';
import { register } from '../../api/endpoints/auth';
import logoMark from '../../assets/logo-mark.png';
import { AuthCard } from '../../components/layout/AuthLayout';
import { errorMessage } from './errorMessage';
import { PasswordField } from './PasswordField';
import { TextField } from './TextField';

/** Copie de register.xhtml ; pas de champ de confirmation (§7.7), puis /login?registered=true. */
export function RegisterPage() {
  const navigate = useNavigate();
  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [pending, setPending] = useState(false);

  const submit = async (event: FormEvent) => {
    event.preventDefault();
    setPending(true);
    setError(null);
    try {
      await register({ name, email, password });
      await navigate('/login?registered=true');
    } catch (e) {
      setError(errorMessage(e, 'Registration failed'));
      setPending(false);
    }
  };

  return (
    <AuthCard>
      <div className="auth-logo">
        <img src={logoMark} alt="InterviewAI" className="auth-logo-img-mark" />
      </div>
      <h1 className="auth-title">Create your account</h1>
      <p className="auth-subtitle">Simulated interviews, detailed feedback on every answer</p>

      {error && (
        <div className="alert-error" role="alert">
          {error}
        </div>
      )}

      <form id="registerForm" onSubmit={(e) => void submit(e)}>
        <div className="form-group">
          <label className="form-label-custom" htmlFor="name">
            Full Name
          </label>
          <TextField
            id="name"
            icon="person"
            value={name}
            onChange={setName}
            placeholder="Your full name"
            autoComplete="name"
          />
        </div>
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
            placeholder="8 characters minimum"
            autoComplete="new-password"
          />
        </div>
        <button type="submit" className="btn-light-custom mt-2" disabled={pending}>
          Create my account
        </button>
      </form>

      <div className="auth-footer mt-3">
        Already have an account?
        <Link to="/login"> Sign in</Link>
      </div>
    </AuthCard>
  );
}

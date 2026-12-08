import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse } from 'msw';
import { mockDb } from './mocks/handlers';
import { renderApp } from './test/renderApp';
import { server } from './test/server';

const signedInAs = (email: string) => mockDb.signIn(email);

describe('gardes et routage (§7.3)', () => {
  it('renvoie un visiteur non connecté vers /login', async () => {
    const { router } = renderApp('/history');
    expect(await screen.findByRole('heading', { name: 'Welcome back' })).toBeInTheDocument();
    expect(router.state.location.pathname).toBe('/login');
  });

  it('redirige / vers /dashboard et /login vers /dashboard une fois connecté', async () => {
    signedInAs('ana@example.com');
    const { router } = renderApp('/');
    expect(await screen.findByRole('heading', { name: 'Good day, Ana Martin' })).toBeInTheDocument();
    expect(router.state.location.pathname).toBe('/dashboard');

    await router.navigate('/login');
    await waitFor(() => expect(router.state.location.pathname).toBe('/dashboard'));
  });

  it('renvoie un non-admin vers /dashboard sur les pages admin, comme AuthFilter', async () => {
    signedInAs('ana@example.com');
    const { router } = renderApp('/admin/users');
    await waitFor(() => expect(router.state.location.pathname).toBe('/dashboard'));
  });

  it('ouvre les pages admin à un admin', async () => {
    signedInAs('admin@example.com');
    renderApp('/admin/users');
    expect(await screen.findByRole('heading', { name: 'User Management' })).toBeInTheDocument();
    expect(document.title).toBe('Admin — Users — InterviewAI');
  });

  it("affiche la page d'erreur sur une route inconnue, avec Go Home selon la connexion", async () => {
    renderApp('/nope');
    expect(await screen.findByRole('heading', { name: 'Something went wrong' })).toBeInTheDocument();
    await waitFor(() =>
      expect(screen.getByRole('link', { name: /Go Home/ })).toHaveAttribute('href', '/login'),
    );
  });

  it('renvoie vers /login quand une requête authentifiée reçoit 401 (session expirée)', async () => {
    signedInAs('ana@example.com');
    const { router } = renderApp('/dashboard');
    await screen.findByRole('heading', { name: 'Good day, Ana Martin' });

    // Le cookie expire côté serveur : la prochaine requête authentifiée reçoit 401.
    server.use(http.get('/interview-ai/api/history', () => new HttpResponse(null, { status: 401 })));
    mockDb.currentUserId = null;
    const { api } = await import('./api/client');
    await api('/history').catch(() => undefined);

    await waitFor(() => expect(router.state.location.pathname).toBe('/login'));
  });
});

describe('layout (base.xhtml, sidebar.xhtml, topbar.xhtml)', () => {
  it("montre l'utilisateur, le lien actif et cache la section admin à un utilisateur", async () => {
    signedInAs('ana@example.com');
    renderApp('/progress');
    const nav = await screen.findByRole('navigation', { name: 'Main' });

    expect(within(nav).getByRole('link', { name: 'Progress' })).toHaveClass('nav-link', 'active');
    expect(within(nav).getByRole('link', { name: 'Dashboard' })).not.toHaveClass('active');
    expect(within(nav).queryByRole('link', { name: 'Admin' })).not.toBeInTheDocument();
    expect(screen.getByText('Ana Martin', { selector: '.topbar-name' })).toBeInTheDocument();
    expect(screen.getAllByText('A', { selector: '.user-avatar, .topbar-avatar' })).toHaveLength(2);
    expect(screen.getByText('USER', { selector: '.user-role' })).toBeInTheDocument();
    expect(document.title).toBe('Progress — InterviewAI');
  });

  it('montre la section admin à un admin', async () => {
    signedInAs('admin@example.com');
    renderApp('/admin/dashboard');
    const nav = await screen.findByRole('navigation', { name: 'Main' });
    expect(within(nav).getByRole('link', { name: 'Admin' })).toHaveClass('nav-link', 'admin-link', 'active');
    expect(within(nav).getByRole('link', { name: 'Users' })).toHaveAttribute('href', '/admin/users');
  });
});

describe('authentification (§7.4)', () => {
  it('connecte, affiche le dashboard puis déconnecte', async () => {
    const user = userEvent.setup();
    const { router } = renderApp('/login');

    await user.type(await screen.findByLabelText('Email'), 'ana@example.com');
    await user.type(screen.getByLabelText('Password'), 'password');
    await user.click(screen.getByRole('button', { name: 'Sign In' }));

    expect(await screen.findByRole('heading', { name: 'Good day, Ana Martin' })).toBeInTheDocument();
    expect(router.state.location.pathname).toBe('/dashboard');

    await user.click(screen.getByRole('button', { name: 'Logout' }));
    expect(await screen.findByRole('heading', { name: 'Welcome back' })).toBeInTheDocument();
    expect(mockDb.currentUserId).toBeNull();
  });

  it("affiche l'erreur du serveur sur de mauvais identifiants", async () => {
    const user = userEvent.setup();
    renderApp('/login');
    await user.type(await screen.findByLabelText('Email'), 'ana@example.com');
    await user.type(screen.getByLabelText('Password'), 'wrong');
    await user.click(screen.getByRole('button', { name: 'Sign In' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('Invalid credentials');
    expect(screen.getByRole('button', { name: 'Sign In' })).toBeEnabled();
  });

  it('bascule la visibilité du mot de passe et pose has-value', async () => {
    const user = userEvent.setup();
    renderApp('/login');
    const password = await screen.findByLabelText('Password');
    expect(password).toHaveAttribute('type', 'password');

    await user.type(password, 'x');
    expect(password.closest('.field-icon-wrap')).toHaveClass('has-value');
    await user.click(screen.getByRole('button', { name: 'Show password' }));
    expect(password).toHaveAttribute('type', 'text');
    expect(screen.getByRole('button', { name: 'Hide password' })).toHaveClass('bi-eye-slash');
  });

  it('inscrit sans confirmation puis renvoie vers /login?registered=true', async () => {
    const user = userEvent.setup();
    let body: unknown;
    server.events.on('request:start', async ({ request }) => {
      if (request.url.endsWith('/auth/register')) body = await request.clone().json();
    });
    const { router } = renderApp('/register');

    await user.type(await screen.findByLabelText('Full Name'), 'Bob');
    await user.type(screen.getByLabelText('Email'), 'bob@example.com');
    await user.type(screen.getByLabelText('Password'), 'secret123');
    await user.click(screen.getByRole('button', { name: 'Create my account' }));

    expect(await screen.findByText('Account created! Please sign in.')).toBeInTheDocument();
    expect(router.state.location.search).toBe('?registered=true');
    expect(body).toEqual({ name: 'Bob', email: 'bob@example.com', password: 'secret123' });
    server.events.removeAllListeners();
  });

  it("affiche l'erreur d'inscription du serveur", async () => {
    const user = userEvent.setup();
    renderApp('/register');
    await user.type(await screen.findByLabelText('Full Name'), 'Ana');
    await user.type(screen.getByLabelText('Email'), 'ana@example.com');
    await user.type(screen.getByLabelText('Password'), 'secret123');
    await user.click(screen.getByRole('button', { name: 'Create my account' }));
    expect(await screen.findByRole('alert')).toHaveTextContent('Email already in use');
  });
});

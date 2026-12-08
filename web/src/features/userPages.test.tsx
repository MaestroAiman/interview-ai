import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse } from 'msw';
import { mockDb } from '../mocks/handlers';
import { sessionData } from '../mocks/sessionData';
import { renderApp } from '../test/renderApp';
import { server } from '../test/server';

beforeEach(() => mockDb.signIn('ana@example.com'));

describe('dashboard (dashboard.xhtml, W1)', () => {
  it('affiche les statistiques, le graphique et les sessions récentes', async () => {
    renderApp('/dashboard');
    expect(await screen.findByRole('heading', { name: 'Good day, Ana Martin' })).toBeInTheDocument();
    expect(await screen.findByText('Human Resources', { selector: '.stat-cell-value' })).toBeInTheDocument();
    const stats = document.querySelectorAll('.stat-cell-value');
    expect(stats[0]).toHaveTextContent('2');
    expect(stats[3]).toHaveTextContent('0');
    await waitFor(() =>
      expect(screen.getByRole('img', { name: 'Score trend' })).toHaveAttribute('data-chart', 'true'),
    );

    const table = screen.getByRole('table');
    expect(within(table).getAllByRole('row')).toHaveLength(3);
    expect(within(table).getAllByRole('link', { name: 'Review' })[0]).toHaveAttribute(
      'href',
      `/results/${mockDb.sessions[1]!.session.id}`,
    );
  });

  it('bascule la plage du graphique (pill tabs)', async () => {
    const user = userEvent.setup();
    renderApp('/dashboard');
    const last5 = await screen.findByRole('button', { name: 'Last 5' });
    expect(screen.getByRole('button', { name: 'All' })).toHaveAttribute('aria-pressed', 'true');
    await user.click(last5);
    expect(last5).toHaveAttribute('aria-pressed', 'true');
    expect(last5).toHaveClass('pill-tab', 'active');
  });

  it('invite à démarrer quand il n’y a aucune session', async () => {
    mockDb.sessions = [];
    renderApp('/dashboard');
    expect(await screen.findByText('No sessions yet. Start your first interview!')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Get Started' })).toHaveAttribute('href', '/setup');
  });
});

describe('historique (history.xhtml, E8)', () => {
  it('liste les sessions et pagine par 20', async () => {
    const user = userEvent.setup();
    for (let i = 0; i < 21; i++) {
      const day = String(i + 1).padStart(2, '0');
      mockDb.sessions.push(
        sessionData(
          'u-1',
          { position: `Role ${i}`, type: 'DOMAIN', difficulty: 'SENIOR', questionCount: 5 },
          `2026-10-${day}T10:00:00Z`,
        ),
      );
    }
    const { router } = renderApp('/history');
    expect(await screen.findByRole('heading', { name: 'Session History' })).toBeInTheDocument();
    expect(await screen.findByText('Role 20')).toBeInTheDocument();

    const pager = screen.getByRole('navigation', { name: 'History pages' });
    await user.click(within(pager).getByRole('button', { name: /Next/ }));
    await waitFor(() => expect(router.state.location.search).toBe('?page=2'));
    expect(await screen.findByText('Role 0')).toBeInTheDocument();
    expect(screen.queryByText('Role 20')).not.toBeInTheDocument();
  });
});

describe('progression (progress.xhtml)', () => {
  it('dessine les deux graphiques à partir des sessions terminées', async () => {
    renderApp('/progress');
    await waitFor(() => expect(document.querySelectorAll('canvas[data-chart="true"]')).toHaveLength(2));
  });
});

describe('profil (profile.xhtml)', () => {
  it('met à jour le poste visé', async () => {
    const user = userEvent.setup();
    renderApp('/profile');
    const field = await screen.findByLabelText(/Target Position/);
    await user.clear(field);
    await user.type(field, 'Tech Lead');
    await user.click(screen.getByRole('button', { name: /Save/ }));
    expect(await screen.findByText('Profile updated.')).toBeInTheDocument();
    expect(mockDb.users[0]?.targetPosition).toBe('Tech Lead');
  });
});

describe('résultats (results.xhtml, E2 à E4)', () => {
  it('affiche le score, la synthèse et le détail dépliable avec la question', async () => {
    const user = userEvent.setup();
    const { session } = mockDb.sessions[0]!;
    renderApp(`/results/${session.id}`);
    expect(await screen.findByTestId('overall-score')).toHaveTextContent(session.formattedOverallScore);
    expect(screen.getByRole('heading', { name: 'Session Summary' })).toBeInTheDocument();
    expect(screen.getByText('Almost ready')).toBeInTheDocument();
    // E2 : sentiment nul et profondeur renseignée → le 3e critère est « Depth ».
    expect(screen.getAllByText('Depth').length).toBeGreaterThan(0);

    const row = screen.getAllByRole('button', { name: /Question 1/ })[0];
    expect(row).toHaveAttribute('aria-expanded', 'false');
    await user.click(row!);
    expect(row).toHaveAttribute('aria-expanded', 'true');
    expect(screen.getByText('Tell me about a project you are proud of.')).toBeVisible();
  });

  it('affiche « Session not found. » pour une session inconnue ou d’un autre utilisateur', async () => {
    mockDb.sessions.push(
      sessionData(
        'a-1',
        { position: 'X', type: 'HR', difficulty: 'MID', questionCount: 5 },
        '2026-11-01T00:00:00Z',
      ),
    );
    const id = mockDb.sessions.at(-1)!.session.id;
    renderApp(`/results/${id}`);
    expect(await screen.findByText('Session not found.')).toBeInTheDocument();
  });

  it('remonte une erreur serveur sans la confondre avec une absence', async () => {
    server.use(
      http.get('/interview-ai/api/history/:id/details', () =>
        HttpResponse.json({ error: 'Boom' }, { status: 500 }),
      ),
    );
    renderApp(`/results/${mockDb.sessions[0]!.session.id}`);
    expect(await screen.findByText(/Boom/)).toBeInTheDocument();
  });
});

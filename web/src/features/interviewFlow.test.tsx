import { act, cleanup, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse } from 'msw';
import { mockDb } from '../mocks/handlers';
import { sessionData } from '../mocks/sessionData';
import { renderApp } from '../test/renderApp';
import { server } from '../test/server';

beforeEach(() => mockDb.signIn('ana@example.com'));

/** Session en cours de 2 questions pour ana, prête à être jouée. */
function startedSession() {
  const data = sessionData('u-1', {
    position: 'Java Developer',
    type: 'TECHNICAL',
    difficulty: 'MID',
    questionCount: 2,
  });
  mockDb.sessions.push(data);
  return data.session.id;
}

describe('setup manuel (setup.xhtml)', () => {
  it('valide le poste en ligne (E6) puis lance la session', async () => {
    const user = userEvent.setup();
    const { router } = renderApp('/setup');
    await user.click(await screen.findByRole('button', { name: /Configure Manually/ }));
    await user.click(screen.getByRole('button', { name: /Human Resources/ }));
    await user.click(screen.getByRole('button', { name: 'Next →' }));

    await user.click(screen.getByRole('button', { name: 'Next →' }));
    expect(screen.getByRole('alert')).toHaveTextContent('Please enter a job position');
    await user.click(screen.getByRole('button', { name: 'Data Scientist' }));
    await user.click(screen.getByRole('button', { name: 'Next →' }));

    await user.click(screen.getByRole('button', { name: /Senior/ }));
    await user.click(screen.getByRole('button', { name: 'Next →' }));
    await user.click(screen.getByRole('button', { name: 'Next →' }));

    expect(screen.getByTestId('confirm-type')).toHaveTextContent('HR');
    expect(screen.getByTestId('confirm-position')).toHaveTextContent('Data Scientist');
    expect(screen.getByTestId('confirm-difficulty')).toHaveTextContent('SENIOR');
    await user.click(screen.getByRole('button', { name: 'Launch Interview' }));

    await waitFor(() => expect(router.state.location.pathname).toMatch(/^\/session\//));
    const created = mockDb.sessions.at(-1)!.session;
    expect(created).toMatchObject({
      type: 'HR',
      position: 'Data Scientist',
      difficulty: 'SENIOR',
      questionCount: 10,
    });
  });

  it('saute la passerelle depuis le Quick Start du dashboard', async () => {
    renderApp('/setup?type=DOMAIN');
    expect(await screen.findByRole('heading', { name: 'Choose Interview Type' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Domain Specific/ })).toHaveAttribute('aria-pressed', 'true');
  });
});

describe('setup par CV (setup.js)', () => {
  const pdf = () => new File(['%PDF-1.4'], 'cv.pdf', { type: 'application/pdf' });

  it('préremplit la configuration recommandée par l’IA', async () => {
    const user = userEvent.setup();
    renderApp('/setup');
    await user.click(await screen.findByRole('button', { name: /Upload My CV/ }));
    await user.upload(screen.getByTestId('cv-file-input'), pdf());
    expect(screen.getByText('cv.pdf')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Analyse CV →' }));

    expect(await screen.findByRole('heading', { name: 'Ready to Start?' })).toBeInTheDocument();
    expect(screen.getByTestId('confirm-position')).toHaveTextContent('Java Developer');
    expect(screen.getAllByText('AI suggested')).toHaveLength(3);
    expect(screen.getByText(/Spring Boot and microservices/)).toBeInTheDocument();
  });

  it('bascule en configuration manuelle quand l’analyse échoue', async () => {
    mockDb.cvFails = true;
    const user = userEvent.setup();
    renderApp('/setup');
    await user.click(await screen.findByRole('button', { name: /Upload My CV/ }));
    await user.upload(screen.getByTestId('cv-file-input'), pdf());
    await user.click(screen.getByRole('button', { name: 'Analyse CV →' }));

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'AI service unavailable. Switching to manual setup.',
    );
    expect(
      await screen.findByRole('heading', { name: 'Choose Interview Type' }, { timeout: 4000 }),
    ).toBeInTheDocument();
  });
});

describe('session adaptative (session.xhtml, E1)', () => {
  it('enchaîne feedback, question suivante puis résultats', async () => {
    const user = userEvent.setup();
    const id = startedSession();
    const { router } = renderApp(`/session/${id}`);

    expect(await screen.findByText('Tell me about a project you are proud of.')).toBeInTheDocument();
    expect(screen.getByTestId('question-index')).toHaveTextContent('1');
    await user.type(
      screen.getByLabelText('Your answer'),
      'I shipped a payment platform used by thousands of people',
    );
    await user.click(screen.getByRole('button', { name: 'Send answer' }));

    expect(await screen.findByTestId('feedback-score')).toHaveTextContent('6.0');
    await user.click(screen.getByRole('button', { name: /Next Question/ }));
    expect(
      await screen.findByText('How do you design a REST API that stays backward compatible?'),
    ).toBeInTheDocument();
    expect(screen.getByText(/QUESTION 1 · ANSWERED · 6.0/)).toBeInTheDocument();

    await user.type(screen.getByLabelText('Your answer'), 'Versioning{Control>}{Enter}{/Control}');
    await waitFor(() => expect(mockDb.sessions.at(-1)!.answers).toHaveLength(2));
    await user.click(await screen.findByRole('button', { name: /Next Question/ }));

    await waitFor(() => expect(router.state.location.pathname).toBe(`/results/${id}`), { timeout: 3000 });
    expect(await screen.findByRole('heading', { name: 'Session Summary' })).toBeInTheDocument();
  });

  it('restaure la réponse quand l’envoi échoue (E7)', async () => {
    server.use(
      http.post('/interview-ai/api/sessions/:id/answer', () =>
        HttpResponse.json({ error: 'AI service unavailable.' }, { status: 502 }),
      ),
    );
    const user = userEvent.setup();
    renderApp(`/session/${startedSession()}`);
    const field = await screen.findByLabelText('Your answer');
    await user.type(field, 'My answer');
    await user.click(screen.getByRole('button', { name: 'Send answer' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('AI service unavailable.');
    expect(field).toHaveValue('My answer');
  });

  it('envoie la réponse en cours quand le minuteur atteint 0', async () => {
    vi.useFakeTimers({ shouldAdvanceTime: true });
    try {
      const user = userEvent.setup({ advanceTimers: vi.advanceTimersByTime });
      renderApp(`/session/${startedSession()}`);
      await user.type(await screen.findByLabelText('Your answer'), 'Out of time');
      await act(() => vi.advanceTimersByTimeAsync(60_000));
      await waitFor(() => expect(mockDb.sessions.at(-1)!.answers[0]?.text).toBe('Out of time'));
      expect(await screen.findByTestId('feedback-score')).toHaveTextContent('4.0');
    } finally {
      vi.useRealTimers();
    }
  });

  it('reprend une session en cours à la première question sans feedback', async () => {
    const user = userEvent.setup();
    const id = startedSession();
    renderApp(`/session/${id}`);
    await user.type(await screen.findByLabelText('Your answer'), 'First answer');
    await user.click(screen.getByRole('button', { name: 'Send answer' }));
    await screen.findByTestId('feedback-score');
    cleanup();

    renderApp(`/session/${id}`);
    expect(
      await screen.findByText('How do you design a REST API that stays backward compatible?'),
    ).toBeInTheDocument();
    expect(screen.getByTestId('question-index')).toHaveTextContent('2');
    expect(screen.getByText(/QUESTION 1 · ANSWERED · 4.0/)).toBeInTheDocument();
  });

  it('redirige une session terminée vers ses résultats', async () => {
    const id = mockDb.sessions[0]!.session.id;
    const { router } = renderApp(`/session/${id}`);
    await waitFor(() => expect(router.state.location.pathname).toBe(`/results/${id}`));
  });
});

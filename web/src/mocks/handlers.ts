// API simulée (MSW) pour les tests et `npm run dev:mock`. Les réponses suivent le contrat figé
// (backend/docs/openapi.yaml) ; les règles métier sont simplifiées (score selon la longueur de la réponse).
import { http, HttpResponse } from 'msw';
import type {
  AdminUserCreateRequest,
  AdminUserUpdateRequest,
  AuthResponse,
  LoginRequest,
  ProfileResponse,
  RegisterRequest,
  StartSessionRequest,
  SubmitAnswerRequest,
  UpdateProfileRequest,
} from '../api/types';
import {
  answerOf,
  feedbackFor,
  newQuestion,
  seedSessions,
  sessionData,
  summaryOf,
  type SessionData,
} from './sessionData';
import { typeLabel } from '../lib/constants';

const API = '/interview-ai/api';

interface MockUser extends ProfileResponse {
  password: string;
  createdAt: string;
}

const seed = (): MockUser[] => [
  {
    id: 'u-1',
    name: 'Ana Martin',
    email: 'ana@example.com',
    password: 'password',
    targetPosition: 'Java Developer',
    role: 'USER',
    createdAt: '2026-09-01T08:00:00Z',
  },
  {
    id: 'a-1',
    name: 'Admin',
    email: 'admin@example.com',
    password: 'password',
    targetPosition: '',
    role: 'ADMIN',
    createdAt: '2026-08-15T08:00:00Z',
  },
];

/** État en mémoire : utilisateurs, sessions d'entretien et utilisateur connecté (le « cookie »). */
export const mockDb = {
  users: seed(),
  sessions: seedSessions(),
  currentUserId: null as string | null,
  /** Échec simulé de l'analyse de CV (tests du repli en mode manuel). */
  cvFails: false,
  reset() {
    this.users = seed();
    this.sessions = seedSessions();
    this.currentUserId = null;
    this.cvFails = false;
  },
  signIn(email: string) {
    this.currentUserId = this.users.find((u) => u.email === email)?.id ?? null;
  },
};

const current = () => mockDb.users.find((u) => u.id === mockDb.currentUserId);
const profileOf = (u: MockUser): ProfileResponse => ({
  id: u.id,
  name: u.name,
  email: u.email,
  targetPosition: u.targetPosition,
  role: u.role,
});
const auth = (u: MockUser): AuthResponse => ({
  token: `mock-jwt-${u.id}`,
  userId: u.id,
  name: u.name,
  role: u.role,
});

const error = (status: number, message: string) => HttpResponse.json({ error: message }, { status });
const empty = (status = 204) => new HttpResponse(null, { status });
const unauthorized = () => error(401, 'Unauthorized');

/** Session visible par l'utilisateur connecté (E10 : 404 si absente, 403 si elle appartient à un autre). */
function ownedSession(id: string, allowAdmin = false): SessionData | Response {
  const user = current();
  if (!user) return unauthorized();
  const data = mockDb.sessions.find((s) => s.session.id === id);
  if (!data) return error(404, 'Session not found');
  if (data.session.userId !== user.id && !(allowAdmin && user.role === 'ADMIN')) {
    return error(403, 'Access denied');
  }
  return data;
}

const newestFirst = (list: SessionData[]) =>
  [...list].sort((a, b) => (b.session.startedAt ?? '').localeCompare(a.session.startedAt ?? ''));
const mine = () => newestFirst(mockDb.sessions.filter((s) => s.session.userId === mockDb.currentUserId));

/** Série chronologique des sessions terminées (E5). */
function progressSeries(list: SessionData[]) {
  const completed = [...list].reverse().filter((s) => s.session.status === 'COMPLETED');
  return {
    labels: completed.map((_, i) => `Session ${i + 1}`),
    scores: completed.map((s) => s.session.overallScore),
  };
}

function bestType(list: SessionData[]): string {
  const counts = new Map<string, number>();
  for (const s of list) counts.set(s.session.type, (counts.get(s.session.type) ?? 0) + 1);
  let best: string | null = null;
  for (const [type, n] of counts) if (best === null || n > (counts.get(best) ?? 0)) best = type;
  return best ? typeLabel(best) : '—';
}

function requireAdmin(): Response | null {
  const user = current();
  if (!user) return unauthorized();
  return user.role === 'ADMIN' ? null : error(403, 'Access denied');
}

export const handlers = [
  http.post(`${API}/auth/login`, async ({ request }) => {
    const { email, password } = (await request.json()) as LoginRequest;
    const user = mockDb.users.find((u) => u.email === email && u.password === password);
    if (!user) return HttpResponse.json({ error: 'Invalid credentials' }, { status: 401 });
    mockDb.currentUserId = user.id;
    return HttpResponse.json(auth(user));
  }),

  http.post(`${API}/auth/register`, async ({ request }) => {
    const { name, email, password } = (await request.json()) as RegisterRequest;
    if (mockDb.users.some((u) => u.email === email)) {
      return HttpResponse.json({ error: 'Email already in use' }, { status: 409 });
    }
    const user: MockUser = {
      id: `u-${mockDb.users.length + 1}`,
      name,
      email,
      password,
      targetPosition: '',
      role: 'USER',
      createdAt: new Date().toISOString(),
    };
    mockDb.users.push(user);
    return HttpResponse.json(auth(user));
  }),

  http.post(`${API}/auth/logout`, () => {
    mockDb.currentUserId = null;
    return new HttpResponse(null, { status: 200, headers: { 'Content-Length': '0' } });
  }),

  http.get(`${API}/profile`, () => {
    const user = current();
    if (!user) return HttpResponse.json({ error: 'Unauthorized' }, { status: 401 });
    return HttpResponse.json(profileOf(user));
  }),

  http.put(`${API}/profile`, async ({ request }) => {
    const user = current();
    if (!user) return unauthorized();
    const { name, targetPosition } = (await request.json()) as UpdateProfileRequest;
    user.name = name;
    user.targetPosition = targetPosition;
    return HttpResponse.json({ message: 'Profile updated' });
  }),

  http.get(`${API}/dashboard`, () => {
    if (!current()) return unauthorized();
    const list = mine();
    const avg = list.length ? list.reduce((t, s) => t + s.session.overallScore, 0) / list.length : 0;
    return HttpResponse.json({
      totalSessions: list.length,
      averageScore: avg,
      averageScoreFormatted: avg.toFixed(1),
      bestType: bestType(list),
      streakDays: 0,
      recentSessions: list.slice(0, 5).map((s) => s.session),
      chart: progressSeries(list),
    });
  }),

  http.get(`${API}/progress`, () => {
    if (!current()) return unauthorized();
    return HttpResponse.json(progressSeries(mine()));
  }),

  http.get(`${API}/history`, ({ request }) => {
    if (!current()) return unauthorized();
    const url = new URL(request.url);
    const page = Number(url.searchParams.get('page') ?? 0);
    const size = Number(url.searchParams.get('size') ?? 20);
    const list = mine();
    return HttpResponse.json({
      sessions: list.slice(page * size, page * size + size).map((s) => s.session),
      page,
      size,
      totalElements: list.length,
      totalPages: Math.ceil(list.length / size),
    });
  }),

  http.get(`${API}/history/:id/details`, ({ params }) => {
    const data = ownedSession(String(params.id), true);
    if (data instanceof Response) return data;
    const { session, questions, answers, feedbacks } = data;
    return HttpResponse.json({ session, questions, answers, feedbacks });
  }),

  http.post(`${API}/cv/analyze`, async ({ request }) => {
    if (!current()) return unauthorized();
    const form = await request.formData();
    if (!form.get('file')) return error(400, 'No file uploaded');
    if (mockDb.cvFails) return error(502, 'AI service unavailable.');
    return HttpResponse.json({
      position: 'Java Developer',
      type: 'TECHNICAL',
      difficulty: 'MID',
      reasoning: 'Four years of Spring Boot and microservices experience.',
    });
  }),

  http.post(`${API}/sessions/start`, async ({ request }) => {
    const user = current();
    if (!user) return unauthorized();
    const body = (await request.json()) as StartSessionRequest;
    if (!body.position.trim()) return error(400, 'Position is required');
    const data = sessionData(user.id, body);
    mockDb.sessions.push(data);
    return HttpResponse.json({ sessionId: data.session.id, firstQuestion: data.questions[0] });
  }),

  http.get(`${API}/sessions/:id`, ({ params }) => {
    const data = ownedSession(String(params.id));
    if (data instanceof Response) return data;
    return HttpResponse.json({
      ...data,
      totalQuestions: data.session.questionCount,
      answeredCount: data.answers.length,
    });
  }),

  http.post(`${API}/sessions/:id/answer`, async ({ params, request }) => {
    const data = ownedSession(String(params.id));
    if (data instanceof Response) return data;
    const { questionId, answerText } = (await request.json()) as SubmitAnswerRequest;
    const question = data.questions.find((q) => q.id === questionId);
    if (!question) return error(404, 'Question not found');
    if (data.session.status !== 'IN_PROGRESS') return error(409, 'Session is not in progress');
    const feedback = feedbackFor(question, answerText);
    data.answers.push(answerOf(question, answerText));
    data.feedbacks.push(feedback);
    if (question.order < data.session.questionCount) {
      const next = newQuestion(data.session, question.order + 1);
      data.questions.push(next);
      return HttpResponse.json({ feedback, nextQuestion: next, sessionSummary: null });
    }
    return HttpResponse.json({ feedback, nextQuestion: null, sessionSummary: summaryOf(data) });
  }),

  http.post(`${API}/sessions/:id/end`, ({ params }) => {
    const data = ownedSession(String(params.id));
    if (data instanceof Response) return data;
    if (data.session.status === 'IN_PROGRESS') summaryOf(data);
    return HttpResponse.json(data.session);
  }),

  http.get(`${API}/admin/dashboard`, () => {
    const denied = requireAdmin();
    if (denied) return denied;
    const all = newestFirst(mockDb.sessions).map((s) => s.session);
    const completed = all.filter((s) => s.status === 'COMPLETED');
    return HttpResponse.json({
      totalUsers: mockDb.users.length,
      completedCount: completed.length,
      inProgressCount: all.filter((s) => s.status === 'IN_PROGRESS').length,
      platformAvgScore: completed.length
        ? completed.reduce((t, s) => t + s.overallScore, 0) / completed.length
        : 0,
      sessions: all.map(({ id, userId, position, type, difficulty, overallScore, status, startedAt }) => ({
        id,
        userId,
        position,
        type,
        difficulty,
        overallScore,
        status,
        startedAt,
      })),
    });
  }),

  http.delete(`${API}/admin/sessions/:id`, ({ params }) => {
    const denied = requireAdmin();
    if (denied) return denied;
    const before = mockDb.sessions.length;
    mockDb.sessions = mockDb.sessions.filter((s) => s.session.id !== params.id);
    return mockDb.sessions.length < before ? empty() : error(404, 'Session not found');
  }),

  http.get(`${API}/admin/users`, () => {
    const denied = requireAdmin();
    if (denied) return denied;
    return HttpResponse.json(mockDb.users.map((u) => ({ ...profileOf(u), createdAt: u.createdAt })));
  }),

  http.post(`${API}/admin/users`, async ({ request }) => {
    const denied = requireAdmin();
    if (denied) return denied;
    const body = (await request.json()) as AdminUserCreateRequest;
    if (!body.name.trim() || !body.email.trim() || !body.password) {
      return error(400, 'Name, email and password are required');
    }
    if (mockDb.users.some((u) => u.email === body.email)) return error(409, 'Email already in use');
    const user: MockUser = {
      ...body,
      id: `u-${mockDb.users.length + 1}`,
      createdAt: new Date().toISOString(),
    };
    mockDb.users.push(user);
    return HttpResponse.json({ ...profileOf(user), createdAt: user.createdAt }, { status: 201 });
  }),

  http.put(`${API}/admin/users/:id`, async ({ params, request }) => {
    const denied = requireAdmin();
    if (denied) return denied;
    const user = mockDb.users.find((u) => u.id === params.id);
    if (!user) return error(404, 'User not found');
    const body = (await request.json()) as AdminUserUpdateRequest;
    if (mockDb.users.some((u) => u.email === body.email && u.id !== user.id)) {
      return error(409, 'Email already in use');
    }
    Object.assign(user, body);
    return new HttpResponse(null, { status: 200, headers: { 'Content-Length': '0' } });
  }),

  http.delete(`${API}/admin/users/:id`, ({ params }) => {
    const denied = requireAdmin();
    if (denied) return denied;
    if (params.id === mockDb.currentUserId) return error(400, 'You cannot delete your own account.');
    const before = mockDb.users.length;
    mockDb.users = mockDb.users.filter((u) => u.id !== params.id);
    return mockDb.users.length < before ? empty() : error(404, 'User not found');
  }),
];

// API simulée (MSW) pour les tests et `npm run dev:mock`. Les réponses suivent le contrat figé
// (backend/docs/openapi.yaml) ; les pages de la phase 6 y ajouteront leurs endpoints.
import { http, HttpResponse } from 'msw';
import type { AuthResponse, LoginRequest, ProfileResponse, RegisterRequest } from '../api/types';

const API = '/interview-ai/api';

interface MockUser extends ProfileResponse {
  password: string;
}

const seed = (): MockUser[] => [
  {
    id: 'u-1',
    name: 'Ana Martin',
    email: 'ana@example.com',
    password: 'password',
    targetPosition: 'Java Developer',
    role: 'USER',
  },
  {
    id: 'a-1',
    name: 'Admin',
    email: 'admin@example.com',
    password: 'password',
    targetPosition: '',
    role: 'ADMIN',
  },
];

/** État en mémoire : utilisateurs et session courante (le « cookie »). */
export const mockDb = {
  users: seed(),
  currentUserId: null as string | null,
  reset() {
    this.users = seed();
    this.currentUserId = null;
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
];

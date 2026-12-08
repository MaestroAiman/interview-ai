// Jeu de données commun aux deux applications (legacy et nouveau backend, même émulateur Firestore).
// Usage : node seed.mjs   (variables : API_URL, EMULATOR_URL)
// Réinitialise l'émulateur, puis crée parity-user@example.com (USER, 3 sessions terminées + 1 en cours),
// parity-setup@example.com (USER sans session : le test du setup lance une vraie session) et
// parity-admin@example.com (ADMIN).
const API = process.env.API_URL ?? 'http://127.0.0.1:8080/interview-ai/api';
const EMULATOR = process.env.EMULATOR_URL ?? 'http://127.0.0.1:8086';
const PROJECT = 'interview-simulator-pfa';
const PASSWORD = 'password123';

async function call(method, path, { token, body, headers } = {}) {
  const res = await fetch(API + path, {
    method,
    headers: { 'Content-Type': 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}), ...headers },
    body: body ? JSON.stringify(body) : undefined,
  });
  const text = await res.text();
  return { status: res.status, json: text ? JSON.parse(text) : null };
}

async function account(name, email) {
  await call('POST', '/auth/register', { body: { name, email, password: PASSWORD } });
  const { status, json } = await call('POST', '/auth/login', { body: { email, password: PASSWORD } });
  if (status !== 200) throw new Error(`connexion de ${email} : ${status}`);
  return json;
}

async function promoteToAdmin(userId) {
  const url = `${EMULATOR}/v1/projects/${PROJECT}/databases/(default)/documents/users/${userId}?updateMask.fieldPaths=role`;
  const res = await fetch(url, {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json', Authorization: 'Bearer owner' },
    body: JSON.stringify({ fields: { role: { stringValue: 'ADMIN' } } }),
  });
  if (!res.ok) throw new Error(`promotion administrateur : ${res.status} ${await res.text()}`);
}

// Base vide : les captures ne doivent dépendre d'aucune exécution précédente.
const cleared = await fetch(`${EMULATOR}/emulator/v1/projects/${PROJECT}/databases/(default)/documents`, { method: 'DELETE' });
if (!cleared.ok) throw new Error(`réinitialisation de l'émulateur : ${cleared.status}`);

const user = await account('Parity User', 'parity-user@example.com');
await account('Parity Setup', 'parity-setup@example.com');
const admin = await account('Parity Admin', 'parity-admin@example.com');
await promoteToAdmin(admin.userId);

const ai = { 'X-AI-Provider': 'ollama' };
const plans = [
  { type: 'TECHNICAL', position: 'Backend Engineer', difficulty: 'SENIOR', questionCount: 3, finish: true },
  { type: 'HR', position: 'Product Manager', difficulty: 'MID', questionCount: 2, finish: true },
  { type: 'DOMAIN', position: 'Data Scientist', difficulty: 'JUNIOR', questionCount: 2, finish: true },
  { type: 'TECHNICAL', position: 'DevOps Engineer', difficulty: 'MID', questionCount: 5, finish: false },
];
for (const plan of plans) {
  const { finish, ...start } = plan;
  const started = await call('POST', '/sessions/start', { token: user.token, body: start, headers: ai });
  if (started.status !== 200) throw new Error(`démarrage : ${started.status}`);
  const sessionId = started.json.sessionId;
  console.log(`${plan.type} ${plan.position} -> ${sessionId}${finish ? '' : ' (en cours)'}`);
  if (!finish) continue;
  let question = started.json.firstQuestion;
  while (question) {
    const answered = await call('POST', `/sessions/${sessionId}/answer`, {
      token: user.token,
      body: { questionId: question.id, answerText: 'I would cache hot data, shard by tenant and measure with metrics.' },
      headers: ai,
    });
    if (answered.status !== 200) throw new Error(`réponse : ${answered.status}`);
    question = answered.json.nextQuestion;
  }
}
console.log('Données prêtes : parity-user, parity-setup et parity-admin (@example.com), mot de passe', PASSWORD);

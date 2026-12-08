// Harnais de parité d'API (MIGRATION_PLAN.md §9.2) : le même scénario est rejoué sur le legacy puis sur
// le nouveau backend (même émulateur Firestore, même faux Ollama, même JWT_SECRET), et les réponses
// normalisées sont comparées : statut, Content-Type, « corps vide », corps JSON.
//
//   node contract.mjs                    compare legacy et nouveau en direct
//   node contract.mjs --write-reference  écrit en plus la référence legacy (contract-reference.json)
//
// Variables : LEGACY_API, NEW_API. Prérequis : `node seed.mjs` (comptes parity-admin / parity-user).
// Écarts additifs permis (P1) : le nouveau backend peut AJOUTER des champs (ex. `id` du profil), jamais en
// retirer ni en modifier : ils sont listés à part, sans faire échouer le harnais.
import { spawnSync } from 'node:child_process';
import { writeFileSync } from 'node:fs';

const LEGACY = process.env.LEGACY_API ?? 'http://127.0.0.1:8090/interview-ai/api';
const NEW = process.env.NEW_API ?? 'http://127.0.0.1:8080/interview-ai/api';
const PASSWORD = 'password123';
const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/;
const ISO = /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(\.\d+)?Z$/;
const JWT = /^[\w-]+\.[\w-]+\.[\w-]+$/;

// ------------------------------------------------------------------ PDF minimal avec du texte
function makePdf(text) {
  const stream = `BT /F1 10 Tf 40 700 Td (${text}) Tj ET`;
  const objs = [
    '<< /Type /Catalog /Pages 2 0 R >>',
    '<< /Type /Pages /Kids [3 0 R] /Count 1 >>',
    '<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Contents 4 0 R /Resources << /Font << /F1 5 0 R >> >> >>',
    `<< /Length ${stream.length} >>\nstream\n${stream}\nendstream`,
    '<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>',
  ];
  let out = '%PDF-1.4\n';
  const offsets = [];
  objs.forEach((o, i) => {
    offsets.push(out.length);
    out += `${i + 1} 0 obj\n${o}\nendobj\n`;
  });
  const xref = out.length;
  out += `xref\n0 ${objs.length + 1}\n0000000000 65535 f \n${offsets.map((o) => `${String(o).padStart(10, '0')} 00000 n \n`).join('')}`;
  out += `trailer\n<< /Size ${objs.length + 1} /Root 1 0 R >>\nstartxref\n${xref}\n%%EOF\n`;
  return Buffer.from(out, 'latin1');
}

// ------------------------------------------------------------------ client + normalisation
function makeRunner(name, base) {
  const labels = new Map();
  const results = new Map();
  let email = '';

  const label = (id, as) => id && labels.set(id, as);
  const norm = (v, key) => {
    if (Array.isArray(v)) {
      const items = v.map((x) => norm(x));
      // Feedbacks et réponses sont rendus dans l'ordre Firestore (A14) : on trie par question.
      if (key === 'feedbacks' || key === 'answers') items.sort((a, b) => String(a?.questionId).localeCompare(String(b?.questionId)));
      return items;
    }
    if (v && typeof v === 'object') return Object.fromEntries(Object.entries(v).map(([k, x]) => [k, norm(x, k)]));
    if (key === 'latencyMs') return '<ms>';
    if (typeof v !== 'string') return v;
    if (UUID.test(v)) return labels.get(v) ?? '<uuid>';
    if (ISO.test(v)) return '<date>';
    if (v === email) return '<email>';
    if (JWT.test(v) && v.length > 80) return '<jwt>';
    return v
      .replaceAll(/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}/g, (u) => labels.get(u) ?? '<uuid>')
      .replaceAll(`-${name}@`, '-<run>@') // adresses propres à chaque exécution
      .replaceAll(/Question \d+\?/g, 'Question <n>?'); // compteur du faux Ollama
  };

  async function call(caseName, method, path, { token, body, headers, form, record = true } = {}) {
    const h = { ...(token ? { Authorization: `Bearer ${token}` } : {}), ...headers };
    let payload;
    if (form) payload = form;
    else if (body !== undefined) {
      h['Content-Type'] = 'application/json';
      payload = typeof body === 'string' ? body : JSON.stringify(body);
    }
    const res = await fetch(base + path, { method, headers: h, body: payload, redirect: 'manual' });
    const raw = await res.text();
    let json = null;
    try {
      json = raw ? JSON.parse(raw) : null;
    } catch {
      /* corps non JSON */
    }
    if (record) {
      results.set(caseName, {
        status: res.status,
        contentType: (res.headers.get('content-type') ?? '').split(';')[0].trim(),
        empty: raw.length === 0,
        body: json === null ? (raw.length > 200 ? `${raw.slice(0, 200)}…` : raw) : norm(json),
      });
    }
    return { status: res.status, json, raw, headers: res.headers };
  }
  return { name, call, label, results, setEmail: (e) => (email = e) };
}

// ------------------------------------------------------------------ scénario
async function scenario(r, adminToken) {
  const email = `contract-${r.name}@example.com`;
  r.setEmail(email);
  const ollama = { 'X-AI-Provider': 'ollama' };
  const start = { type: 'TECHNICAL', position: 'Backend Engineer', difficulty: 'MID', questionCount: 2 };

  // --- authentification
  await r.call('auth: register sans champ', 'POST', '/auth/register', { body: { name: '', email: '', password: '' } });
  await r.call('auth: register', 'POST', '/auth/register', { body: { name: 'Contract User', email, password: PASSWORD } });
  await r.call('auth: register doublon', 'POST', '/auth/register', { body: { name: 'Contract User', email, password: PASSWORD } });
  await r.call('auth: login mot de passe faux', 'POST', '/auth/login', { body: { email, password: 'nope' } });
  await r.call('auth: login inconnu', 'POST', '/auth/login', { body: { email: 'nobody@example.com', password: PASSWORD } });
  const login = await r.call('auth: login', 'POST', '/auth/login', { body: { email, password: PASSWORD } });
  const token = login.json.token;
  r.label(login.json.userId, 'user');
  await r.call('auth: logout', 'POST', '/auth/logout', { token });

  // --- profil
  await r.call('profil: GET sans jeton', 'GET', '/profile');
  await r.call('profil: GET', 'GET', '/profile', { token });
  await r.call('profil: PUT', 'PUT', '/profile', { token, body: { name: 'Contract User', targetPosition: 'Staff Engineer' } });
  await r.call('profil: PUT nom vide', 'PUT', '/profile', { token, body: { name: '  ', targetPosition: 'x' } });
  await r.call('profil: PUT nom trop long', 'PUT', '/profile', { token, body: { name: 'x'.repeat(101), targetPosition: 'x' } });
  await r.call('profil: PUT sans jeton', 'PUT', '/profile', { body: { name: 'x' } });

  // --- sessions adaptatives
  await r.call('session: start sans jeton', 'POST', '/sessions/start', { body: start });
  await r.call('session: start sans type', 'POST', '/sessions/start', { token, body: { ...start, type: undefined }, headers: ollama });
  await r.call('session: start sans position', 'POST', '/sessions/start', { token, body: { ...start, position: ' ' }, headers: ollama });
  await r.call('session: start questionCount 0', 'POST', '/sessions/start', { token, body: { ...start, questionCount: 0 }, headers: ollama });
  await r.call('session: start questionCount 21', 'POST', '/sessions/start', { token, body: { ...start, questionCount: 21 }, headers: ollama });
  await r.call('session: start enum invalide', 'POST', '/sessions/start', { token, body: { ...start, difficulty: 'EXPERT' }, headers: ollama });
  const s1 = await r.call('session: start', 'POST', '/sessions/start', { token, body: start, headers: ollama });
  const sid = s1.json.sessionId;
  r.label(sid, 'session');
  r.label(s1.json.firstQuestion.id, 'q1');
  await r.call('session: GET', 'GET', `/sessions/${sid}`, { token });
  await r.call('session: GET inconnue', 'GET', '/sessions/00000000-0000-4000-8000-000000000000', { token });
  const ans = (qid, text = 'I would cache hot data and shard by tenant.') => ({ questionId: qid, answerText: text });
  await r.call('réponse: sans questionId', 'POST', `/sessions/${sid}/answer`, { token, body: { answerText: 'x' }, headers: ollama });
  await r.call('réponse: sans texte', 'POST', `/sessions/${sid}/answer`, { token, body: { questionId: s1.json.firstQuestion.id }, headers: ollama });
  await r.call('réponse: question inconnue', 'POST', `/sessions/${sid}/answer`, { token, body: ans('00000000-0000-4000-8000-000000000000'), headers: ollama });
  await r.call('réponse: session inconnue', 'POST', '/sessions/00000000-0000-4000-8000-000000000000/answer', { token, body: ans(s1.json.firstQuestion.id), headers: ollama });
  const a1 = await r.call('réponse 1', 'POST', `/sessions/${sid}/answer`, { token, body: ans(s1.json.firstQuestion.id), headers: ollama });
  r.label(a1.json.nextQuestion?.id, 'q2');
  await r.call('réponse 1 rejouée (idempotence)', 'POST', `/sessions/${sid}/answer`, { token, body: ans(s1.json.firstQuestion.id), headers: ollama });
  await r.call('session: GET en cours', 'GET', `/sessions/${sid}`, { token });
  await r.call('réponse 2 (finale, synthèse)', 'POST', `/sessions/${sid}/answer`, { token, body: ans(a1.json.nextQuestion.id), headers: ollama });
  await r.call('réponse 2 rejouée (finale)', 'POST', `/sessions/${sid}/answer`, { token, body: ans(a1.json.nextQuestion.id), headers: ollama });
  await r.call('session: end sur session terminée', 'POST', `/sessions/${sid}/end`, { token, headers: ollama });
  await r.call('session: GET terminée', 'GET', `/sessions/${sid}`, { token });

  const s2 = await r.call('session 2: start', 'POST', '/sessions/start', { token, body: { ...start, questionCount: 3 }, headers: ollama });
  r.label(s2.json.sessionId, 'session2');
  r.label(s2.json.firstQuestion.id, 's2q1');
  await r.call('session 2: end anticipé', 'POST', `/sessions/${s2.json.sessionId}/end`, { token, headers: ollama });

  // --- parcours classique (ancien web)
  const s3 = await r.call('classique: start', 'POST', '/sessions/start', { token, body: start, headers: ollama });
  r.label(s3.json.sessionId, 'session3');
  r.label(s3.json.firstQuestion.id, 's3q1');
  await r.call('classique: /session/answer', 'POST', '/session/answer', {
    token,
    body: { sessionId: s3.json.sessionId, questionId: s3.json.firstQuestion.id, answerText: 'I would use a cache.' },
    headers: ollama,
  });
  await r.call('classique: sans jeton', 'POST', '/session/answer', { body: { sessionId: 'x', questionId: 'y', answerText: 'z' } });

  // --- autre utilisateur (propriété des sessions)
  const other = `contract-${r.name}-other@example.com`;
  await r.call('autre: register', 'POST', '/auth/register', { body: { name: 'Other', email: other, password: PASSWORD }, record: false });
  const otherToken = (await r.call('autre: login', 'POST', '/auth/login', { body: { email: other, password: PASSWORD }, record: false })).json.token;
  await r.call('autre: GET session', 'GET', `/sessions/${sid}`, { token: otherToken });
  await r.call('autre: answer', 'POST', `/sessions/${sid}/answer`, { token: otherToken, body: ans('00000000-0000-4000-8000-000000000000'), headers: ollama });
  await r.call('autre: end', 'POST', `/sessions/${sid}/end`, { token: otherToken, headers: ollama });
  await r.call('autre: détails historique', 'GET', `/history/${sid}/details`, { token: otherToken });

  // --- historique
  await r.call('historique: sans jeton', 'GET', '/history');
  await r.call('historique: défaut', 'GET', '/history', { token });
  await r.call('historique: size=2', 'GET', '/history?page=0&size=2', { token });
  await r.call('historique: page=1&size=2', 'GET', '/history?page=1&size=2', { token });
  await r.call('historique: page=-1&size=500', 'GET', '/history?page=-1&size=500', { token });
  await r.call('historique: détails', 'GET', `/history/${sid}/details`, { token });
  await r.call('historique: détails inconnue', 'GET', '/history/00000000-0000-4000-8000-000000000000/details', { token });
  await r.call('historique: détails (admin, autre utilisateur)', 'GET', `/history/${sid}/details`, { token: adminToken });

  // --- analyse de CV
  const pdfForm = (name, bytes, type = 'application/pdf') => {
    const f = new FormData();
    f.append('file', new Blob([bytes], { type }), name);
    return f;
  };
  await r.call('cv: sans jeton', 'POST', '/cv/analyze', { form: pdfForm('cv.pdf', makePdf('x')) });
  await r.call('cv: sans fichier', 'POST', '/cv/analyze', { token, form: new FormData() });
  await r.call('cv: .txt', 'POST', '/cv/analyze', { token, form: pdfForm('cv.txt', Buffer.from('hello')) });
  await r.call('cv: faux PDF', 'POST', '/cv/analyze', { token, form: pdfForm('cv.pdf', Buffer.from('not a pdf')) });
  await r.call('cv: PDF sans texte exploitable', 'POST', '/cv/analyze', { token, form: pdfForm('cv.pdf', makePdf('short')) });
  await r.call('cv: plus de 5 Mo', 'POST', '/cv/analyze', { token, form: pdfForm('cv.pdf', Buffer.alloc(6 * 1024 * 1024)) });
  const longText = 'Senior Java engineer with ten years of experience building distributed backend systems, APIs and data platforms. '.repeat(3);
  await r.call('cv: PDF avec texte', 'POST', '/cv/analyze', { token, form: pdfForm('cv.pdf', makePdf(longText)), headers: ollama });

  // --- santé de l'IA
  await r.call('santé IA: sans jeton', 'GET', '/health/ai');
  await r.call('santé IA: ollama', 'GET', '/health/ai', { token, headers: ollama });
  await r.call('santé IA: claude sans clé', 'GET', '/health/ai', { token, headers: { 'X-AI-Provider': 'claude' } });
  await r.call('claude sans clé: start', 'POST', '/sessions/start', { token, body: start, headers: { 'X-AI-Provider': 'claude' } });

  // --- administration
  await r.call('admin: dashboard par USER', 'GET', '/admin/dashboard', { token });
  await r.call('admin: dashboard sans jeton', 'GET', '/admin/dashboard');
  await r.call('admin: users par USER', 'GET', '/admin/users', { token });
  await r.call('admin: création par USER', 'POST', '/admin/users', { token, body: { name: 'x', email: 'x@x.io', password: 'p', role: 'ADMIN' } });
  const made = await r.call('admin: création', 'POST', '/admin/users', {
    token: adminToken,
    body: { name: 'Created', email: `created-${r.name}@example.com`, password: PASSWORD, role: 'USER', targetPosition: 'QA' },
  });
  r.label(made.json?.id, 'created');
  await r.call('admin: création doublon', 'POST', '/admin/users', {
    token: adminToken,
    body: { name: 'Created', email: `created-${r.name}@example.com`, password: PASSWORD, role: 'USER' },
  });
  await r.call('admin: mise à jour', 'PUT', `/admin/users/${made.json?.id}`, {
    token: adminToken,
    body: { name: 'Created 2', email: `created-${r.name}@example.com`, targetPosition: 'Dev', role: 'USER' },
  });
  await r.call('admin: mise à jour id inconnu', 'PUT', '/admin/users/00000000-0000-4000-8000-000000000000', {
    token: adminToken,
    body: { name: 'x', email: 'x@x.io', targetPosition: 'x', role: 'USER' },
  });
  await r.call('admin: promotion', 'POST', `/admin/users/${made.json?.id}/promote`, { token: adminToken });
  await r.call('admin: rétrogradation', 'POST', `/admin/users/${made.json?.id}/demote`, { token: adminToken });
  // Le profil legacy n'expose pas l'id : on le lit dans la liste des utilisateurs.
  const users = (await r.call('admin: liste', 'GET', '/admin/users', { token: adminToken, record: false })).json;
  const adminId = (Array.isArray(users) ? users : (users?.users ?? [])).find((u) => u.email === 'parity-admin@example.com')?.id;
  await r.call('admin: rétrogradation de soi', 'POST', `/admin/users/${adminId}/demote`, { token: adminToken });
  await r.call('admin: suppression de soi', 'DELETE', `/admin/users/${adminId}`, { token: adminToken });
  await r.call('admin: suppression', 'DELETE', `/admin/users/${made.json?.id}`, { token: adminToken });
  await r.call('admin: suppression de session', 'DELETE', `/admin/sessions/${s2.json.sessionId}`, { token: adminToken });
  await r.call('benchmark par USER', 'GET', '/benchmark/ai?operation=generate_questions', { token });

  // --- divers
  await r.call('metrics: sans jeton', 'GET', '/metrics');
  await r.call('chemin inconnu', 'GET', '/nope', { token });
  await r.call('chemin /session/start (code mort Android, A6)', 'POST', '/session/start', { token, body: {} });
  return { token, adminToken };
}

// ------------------------------------------------------------------ comparaison
const sortKeys = (v) =>
  Array.isArray(v) ? v.map(sortKeys) : v && typeof v === 'object' ? Object.fromEntries(Object.keys(v).sort().map((k) => [k, sortKeys(v[k])])) : v;

/** Écarts entre le legacy (a) et le nouveau (b) ; les champs en plus dans b sont additifs (permis). */
function diff(a, b, path = '') {
  const out = { changed: [], missing: [], added: [] };
  if (Array.isArray(a) && Array.isArray(b)) {
    if (a.length !== b.length) out.changed.push(`${path || '$'} : ${a.length} éléments contre ${b.length}`);
    for (let i = 0; i < Math.min(a.length, b.length); i++) merge(out, diff(a[i], b[i], `${path}[${i}]`));
  } else if (a && b && typeof a === 'object' && typeof b === 'object' && !Array.isArray(a) && !Array.isArray(b)) {
    for (const k of Object.keys(a)) {
      if (!(k in b)) out.missing.push(`${path}.${k}`);
      else merge(out, diff(a[k], b[k], `${path}.${k}`));
    }
    for (const k of Object.keys(b)) if (!(k in a)) out.added.push(`${path}.${k}`);
  } else if (JSON.stringify(a) !== JSON.stringify(b)) {
    out.changed.push(`${path || '$'} : ${JSON.stringify(a)} contre ${JSON.stringify(b)}`);
  }
  return out;
}
const merge = (t, s) => (t.changed.push(...s.changed), t.missing.push(...s.missing), t.added.push(...s.added));

async function login(base, email) {
  const res = await fetch(`${base}/auth/login`, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ email, password: PASSWORD }) });
  return (await res.json()).token;
}

// Tâche de fond : lecture seule d'abord, des deux côtés, sur les mêmes données (avant que les scénarios ne les modifient).
const adminToken = await login(NEW, 'parity-admin@example.com');
const legacyAdminToken = await login(LEGACY, 'parity-admin@example.com');
const lr = makeRunner('legacy', LEGACY);
const nr = makeRunner('new', NEW);
for (const [r, t] of [[lr, legacyAdminToken], [nr, adminToken]]) {
  await r.call('admin: dashboard (lecture seule)', 'GET', '/admin/dashboard', { token: t });
  await r.call('admin: users (lecture seule)', 'GET', '/admin/users', { token: t });
}
await scenario(lr, legacyAdminToken);
// Les deux backends partagent l'émulateur : on réinitialise les données entre les deux passes pour que
// chacun parte du même état (sinon le second voit les comptes créés par le premier, ex. e-mail vide).
const reseed = spawnSync(process.execPath, [new URL('./seed.mjs', import.meta.url).pathname.replace(/^\/([A-Za-z]:)/, '$1')], {
  env: { ...process.env, API_URL: NEW },
  encoding: 'utf8',
});
if (reseed.status !== 0) throw new Error(`seed.mjs a échoué : ${reseed.stderr || reseed.stdout}`);
await scenario(nr, await login(NEW, 'parity-admin@example.com'));

// Jetons croisés : émis par un backend, acceptés par l'autre (P3).
const crossEmail = 'parity-user@example.com';
const legacyTok = await login(LEGACY, crossEmail);
const newTok = await login(NEW, crossEmail);
for (const [name, base, token] of [['jeton legacy sur nouveau', NEW, legacyTok], ['jeton nouveau sur legacy', LEGACY, newTok]]) {
  const res = await fetch(`${base}/profile`, { headers: { Authorization: `Bearer ${token}` } });
  lr.results.set(name, { status: 200, contentType: 'application/json', empty: false, body: 'accepté' });
  nr.results.set(name, { status: res.status, contentType: 'application/json', empty: false, body: res.status === 200 ? 'accepté' : `refusé (${res.status})` });
}

let failures = 0;
const infos = [];
const rows = [];
for (const [name, a] of lr.results) {
  const b = nr.results.get(name);
  if (!b) {
    rows.push(`✗ ${name} : absent du nouveau`);
    failures++;
    continue;
  }
  const problems = [];
  if (a.status !== b.status) problems.push(`statut ${a.status} contre ${b.status}`);
  if (a.status >= 400 && a.contentType === 'text/html') {
    // Page d'erreur de Tomcat / JSF : aucun client ne lit ce corps (Android ne regarde que le statut),
    // le nouveau backend renvoie un corps vide ou {"error": …}. Seul le statut est comparé.
    if (a.status === b.status) infos.push(`${name} : page d'erreur HTML du legacy remplacée par ${b.empty ? 'un corps vide' : 'du JSON'}`);
  } else {
    if (a.contentType !== b.contentType) problems.push(`Content-Type « ${a.contentType} » contre « ${b.contentType} »`);
    if (a.empty !== b.empty) problems.push(`corps ${a.empty ? 'vide' : 'non vide'} contre ${b.empty ? 'vide' : 'non vide'}`);
    const d = diff(sortKeys(a.body), sortKeys(b.body));
    problems.push(...d.changed.map((c) => `valeur ${c}`), ...d.missing.map((m) => `champ retiré ${m}`));
    if (d.added.length) infos.push(`${name} : champs ajoutés ${d.added.join(', ')}`);
  }
  if (problems.length) {
    failures++;
    rows.push(`✗ ${name}\n      ${problems.join('\n      ')}`);
  } else rows.push(`✓ ${name} [${a.status}]`);
}
console.log(rows.join('\n'));
console.log(`\n${lr.results.size} cas comparés, ${failures} écart(s).`);
if (infos.length) console.log(`Ajouts permis (additifs) :\n  ${infos.join('\n  ')}`);

if (process.argv.includes('--write-reference')) {
  writeFileSync(new URL('./contract-reference.json', import.meta.url), `${JSON.stringify(Object.fromEntries(lr.results), null, 2)}\n`);
  console.log('Référence legacy écrite : contract-reference.json');
}
process.exit(failures ? 1 : 0);

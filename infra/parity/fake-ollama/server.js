// Faux Ollama déterministe pour le harnais de parité (MIGRATION_PLAN.md §9.2).
// Répond à POST /api/chat avec une réponse fixée par opération, reconnue à une phrase du prompt
// (mêmes phrases que ApiEndToEndIT). Latence fixe : DELAY_MS (100 ms par défaut).
const http = require('http');
const DELAY_MS = Number(process.env.DELAY_MS || 100);
let q = 0;

function answer(req) {
  if (req.includes('Respond with:')) return '{"status":"ok"}';
  // Parcours classique du legacy : N questions d'un coup (« Generate exactly N interview questions »).
  const many = /Generate exactly (\d+) interview questions/.exec(req);
  if (many)
    return JSON.stringify({ questions: Array.from({ length: Number(many[1]) }, (_, i) => `Classic question ${i + 1}?`) });
  if (req.includes('Generate ONE interview question'))
    return JSON.stringify({ question: 'Question ' + (++q) + '?', category: 'Design', difficulty: 'intermediate', estimated_duration_seconds: 90, expected_keywords: ['cache'] });
  if (req.includes('Analyze this interview answer objectively'))
    return '{"scores":{"relevance":80,"clarity":70,"depth":60,"vocabulary":75,"examples":50},"global_score":72,"level_assessment":"mid","key_strengths":["structure"],"critical_gaps":["metrics"]}';
  if (req.includes('Generate specific, constructive interview feedback'))
    return '{"positive_points":"Clear","improvement_points":"Add numbers","concrete_advice":"Use STAR","example_answer":"I would...","next_difficulty":"same"}';
  if (req.includes('interview session summary'))
    return '{"overall_score":70,"global_assessment":"Solid","top_strengths":["clarity"],"priority_improvements":["depth"],"recommended_resources":["DDIA"],"readiness_level":"almost_ready"}';
  if (req.includes('expert recruiter'))
    return '{"type":"TECHNICAL","position":"Backend Engineer","difficulty":"SENIOR","reasoning":"Ten years of Java"}';
  return '{}';
}

http.createServer((rq, rs) => {
  if (rq.url === '/health') { rs.end('ok'); return; }
  let body = '';
  rq.on('data', (d) => (body += d));
  rq.on('end', () => {
    setTimeout(() => {
      rs.setHeader('Content-Type', 'application/json');
      rs.end(JSON.stringify({ message: { content: answer(body) } }));
    }, DELAY_MS);
  });
}).listen(11434, () => console.log('fake ollama on 11434'));

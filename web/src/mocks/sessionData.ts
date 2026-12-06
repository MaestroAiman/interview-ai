// Sessions d'entretien simulées : questions, réponses et feedbacks générés sans IA.
import type {
  Answer,
  Feedback,
  InterviewSession,
  Question,
  SessionSummary,
  StartSessionRequest,
} from '../api/types';

export interface SessionData {
  session: InterviewSession;
  questions: Question[];
  answers: Answer[];
  feedbacks: Feedback[];
}

let counter = 0;
const nextId = (prefix: string) => `${prefix}-${++counter}`;
const one = (n: number) => n.toFixed(1);

const QUESTIONS = [
  'Tell me about a project you are proud of.',
  'How do you design a REST API that stays backward compatible?',
  'Describe how you handle a disagreement with a teammate.',
  'How would you find a memory leak in a production service?',
  'What does a good code review look like to you?',
];

export function newQuestion(session: InterviewSession, order: number): Question {
  return {
    id: nextId('q'),
    sessionId: session.id,
    order,
    content: QUESTIONS[(order - 1) % QUESTIONS.length] ?? 'Tell me about yourself.',
    category: session.type === 'HR' ? 'Behavioral' : 'Technical',
    aiDifficulty: session.difficulty,
    estimatedDurationSeconds: 60,
    expectedKeywords: [],
  };
}

/** Score déterministe : 4 + 1 point par tranche de 5 mots, plafonné à 9,5. */
const scoreOf = (text: string) => Math.min(9.5, 4 + Math.floor(text.trim().split(/\s+/).length / 5));

export function feedbackFor(question: Question, answerText: string): Feedback {
  const score = scoreOf(answerText);
  const relevance = Math.min(10, score + 0.5);
  const clarity = Math.max(0, score - 0.5);
  return {
    id: nextId('f'),
    sessionId: question.sessionId,
    questionId: question.id,
    answerText,
    overallScore: score,
    // Critères détaillés de l'IA sur 100 (le 3e critère E2 ramène depthScore sur 10).
    globalScore: score * 10,
    relevanceScore: relevance,
    clarityScore: clarity,
    sentimentScore: 0,
    depthScore: score * 10,
    examplesScore: score * 10,
    vocabularyScore: score * 10,
    formattedOverallScore: one(score),
    formattedRelevanceScore: one(relevance),
    formattedClarityScore: one(clarity),
    formattedSentimentScore: one(0),
    strengths: 'Clear structure.',
    improvements: 'Add a concrete example.',
    suggestedAnswer: 'Situation, task, action, result.',
    shortComment: score >= 7 ? 'Solid answer.' : 'A bit short.',
    levelAssessment: 'Meets expectations',
    positivePoints: 'Well organised.',
    improvementPoints: 'Quantify the impact.',
    concreteAdvice: 'Use the STAR method.',
    exampleAnswer: 'In my last project I…',
    nextDifficulty: question.aiDifficulty,
    keyStrengths: ['Structure'],
    criticalGaps: [],
  };
}

export const answerOf = (question: Question, text: string): Answer => ({
  id: nextId('a'),
  sessionId: question.sessionId,
  questionId: question.id,
  text,
  submittedAt: new Date().toISOString(),
});

const average = (values: number[]) => (values.length ? values.reduce((t, v) => t + v, 0) / values.length : 0);

/** Termine la session (moyennes et synthèse) et renvoie la synthèse, comme le dernier POST /answer. */
export function summaryOf(data: SessionData): SessionSummary {
  const s = data.session;
  const overall = average(data.feedbacks.map((f) => f.overallScore));
  Object.assign(s, {
    status: 'COMPLETED',
    endedAt: new Date().toISOString(),
    overallScore: overall,
    relevanceAvg: average(data.feedbacks.map((f) => f.relevanceScore)),
    clarityAvg: average(data.feedbacks.map((f) => f.clarityScore)),
    sentimentAvg: 0,
    globalAssessment: 'Good foundations; add more concrete examples.',
    readinessLevel: overall >= 7 ? 'ready' : 'almost_ready',
    topStrengths: ['Structure'],
    priorityImprovements: ['Concrete examples'],
    recommendedResources: ['Cracking the Coding Interview'],
  } satisfies Partial<InterviewSession>);
  s.formattedOverallScore = one(s.overallScore);
  s.formattedRelevanceAvg = one(s.relevanceAvg);
  s.formattedClarityAvg = one(s.clarityAvg);
  s.formattedSentimentAvg = one(s.sentimentAvg);
  return {
    overallScore: s.overallScore,
    globalAssessment: s.globalAssessment,
    readinessLevel: s.readinessLevel,
    topStrengths: s.topStrengths,
    priorityImprovements: s.priorityImprovements,
    recommendedResources: s.recommendedResources,
  };
}

function emptySession(userId: string, request: StartSessionRequest, startedAt: string): InterviewSession {
  return {
    id: nextId('s'),
    userId,
    position: request.position,
    type: request.type,
    difficulty: request.difficulty,
    questionCount: request.questionCount,
    status: 'IN_PROGRESS',
    startedAt,
    endedAt: null,
    overallScore: 0,
    relevanceAvg: 0,
    clarityAvg: 0,
    sentimentAvg: 0,
    formattedOverallScore: '0.0',
    formattedRelevanceAvg: '0.0',
    formattedClarityAvg: '0.0',
    formattedSentimentAvg: '0.0',
    globalAssessment: null,
    readinessLevel: null,
    topStrengths: [],
    priorityImprovements: [],
    recommendedResources: [],
  };
}

/** Nouvelle session en cours avec sa première question. */
export function sessionData(
  userId: string,
  request: StartSessionRequest,
  startedAt = new Date().toISOString(),
) {
  const session = emptySession(userId, request, startedAt);
  return { session, questions: [newQuestion(session, 1)], answers: [], feedbacks: [] } satisfies SessionData;
}

/** Session terminée dont toutes les réponses ont été données. */
function completed(userId: string, request: StartSessionRequest, startedAt: string, answers: string[]) {
  const data: SessionData = sessionData(userId, request, startedAt);
  answers.forEach((text, i) => {
    const question = data.questions[i] ?? newQuestion(data.session, i + 1);
    if (!data.questions.includes(question)) data.questions.push(question);
    data.answers.push(answerOf(question, text));
    data.feedbacks.push(feedbackFor(question, text));
  });
  summaryOf(data);
  data.session.endedAt = startedAt;
  return data;
}

/** Deux sessions terminées pour ana@example.com (u-1), aucune pour l'admin. */
export function seedSessions(): SessionData[] {
  counter = 0;
  return [
    completed(
      'u-1',
      { position: 'Java Developer', type: 'TECHNICAL', difficulty: 'MID', questionCount: 2 },
      '2026-11-02T09:30:00Z',
      ['I built a payment service.', 'I version the API and never remove fields from responses.'],
    ),
    completed(
      'u-1',
      { position: 'Java Developer', type: 'HR', difficulty: 'JUNIOR', questionCount: 1 },
      '2026-11-20T14:00:00Z',
      ['I led the migration of a monolith to Spring Boot services, which cut deployment time by half.'],
    ),
  ];
}

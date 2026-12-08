// Calculs de la page de session (§7.7) à partir de GET /api/sessions/:id.
import type { Feedback, Question, SessionStateResponse } from '../../api/types';

export interface AnsweredQuestion {
  index: number;
  text: string;
  score: number;
}

export interface SessionView {
  /** Première question générée sans feedback ; null si toutes ont un feedback (cas limite). */
  current: Question | null;
  /** Numéro affiché de la question courante : answeredCount + 1. */
  index: number;
  /** Rappel estompé : dernière question répondue. */
  previous: AnsweredQuestion | null;
}

export function sessionView(state: SessionStateResponse): SessionView {
  const questions = [...state.questions].sort((a, b) => a.order - b.order);
  const feedbackOf = (q: Question): Feedback | undefined =>
    state.feedbacks.find((f) => f.questionId === q.id);

  let previous: AnsweredQuestion | null = null;
  let current: Question | null = null;
  let answered = 0;
  for (const q of questions) {
    const fb = feedbackOf(q);
    if (!fb) {
      current = q;
      break;
    }
    answered++;
    previous = { index: answered, text: q.content, score: fb.overallScore };
  }
  return { current, index: state.answeredCount + 1, previous };
}

// Répartition des réponses (§7.7) : questions triées par `order`, chacune avec son feedback et sa réponse.
import type { Answer, Feedback, HistoryDetails, Question } from '../../api/types';

export interface BreakdownRow {
  feedback: Feedback;
  question: Question | null;
  /** Texte de la réponse (`answer.text`), ou `feedback.answerText` pour les sessions classiques. */
  answerText: string;
}

export function breakdown({ questions, answers, feedbacks }: HistoryDetails): BreakdownRow[] {
  const answerOf = (questionId: string): Answer | undefined =>
    answers.find((a) => a.questionId === questionId);
  const rows: BreakdownRow[] = [];
  const used = new Set<string>();
  for (const question of [...questions].sort((a, b) => a.order - b.order)) {
    const feedback = feedbacks.find((f) => f.questionId === question.id);
    if (!feedback) continue;
    used.add(feedback.id);
    rows.push({ feedback, question, answerText: answerOf(question.id)?.text ?? feedback.answerText ?? '' });
  }
  // Feedbacks sans question connue (données anciennes) : affichés à la suite, dans l'ordre reçu.
  for (const feedback of feedbacks) {
    if (!used.has(feedback.id))
      rows.push({ feedback, question: null, answerText: feedback.answerText ?? '' });
  }
  return rows;
}

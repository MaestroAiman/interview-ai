// Règle E2 : dans le parcours adaptatif le sentiment n'est pas calculé (0) ; on affiche alors « Depth »
// (depthScore est sur 100, ramené sur 10) pour ne pas montrer une barre toujours vide.
import type { Feedback } from '../api/types';

export interface ThirdCriterion {
  name: 'Sentiment' | 'Depth';
  value: number;
}

export function feedbackThirdCriterion(
  feedback: Pick<Feedback, 'sentimentScore' | 'depthScore'>,
): ThirdCriterion {
  return feedback.sentimentScore === 0 && feedback.depthScore > 0
    ? { name: 'Depth', value: feedback.depthScore / 10 }
    : { name: 'Sentiment', value: feedback.sentimentScore };
}

export function sessionThirdCriterion(sentimentAvg: number, feedbacks: readonly Feedback[]): ThirdCriterion {
  const depths = feedbacks.filter((f) => f.depthScore > 0).map((f) => f.depthScore / 10);
  if (sentimentAvg === 0 && depths.length > 0) {
    return { name: 'Depth', value: depths.reduce((a, b) => a + b, 0) / depths.length };
  }
  return { name: 'Sentiment', value: sentimentAvg };
}

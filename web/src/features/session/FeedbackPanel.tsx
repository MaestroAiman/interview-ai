import type { Feedback } from '../../api/types';
import { Icon } from '../../components/ui/Icon';
import { feedbackThirdCriterion } from '../../lib/criteria';
import { barWidth, scoreColor } from '../../lib/format';

const RING_CIRCUMFERENCE = 2 * Math.PI * 35;

/** Panneau « AI Feedback » de session.xhtml ; toujours rendu pour garder la transition CSS. */
export function FeedbackPanel({ feedback, onNext }: { feedback: Feedback | null; onNext: () => void }) {
  const score = feedback?.overallScore ?? 0;
  const third = feedback ? feedbackThirdCriterion(feedback) : { name: 'Sentiment' as const, value: 0 };
  return (
    <aside className="feedback-panel" aria-label="AI Feedback" aria-hidden={!feedback}>
      <div className="feedback-header">
        <h5>AI Feedback</h5>
        <button
          type="button"
          className="btn-next"
          onClick={onNext}
          disabled={!feedback}
          tabIndex={feedback ? 0 : -1}
        >
          Next Question <Icon name="arrow-right" />
        </button>
      </div>
      <div className="feedback-score">
        <div className="score-ring-container">
          <svg className="score-ring" viewBox="0 0 80 80" width="80" height="80">
            <circle cx="40" cy="40" r="35" className="ring-track" />
            <circle
              cx="40"
              cy="40"
              r="35"
              className="ring-fill"
              style={
                feedback
                  ? {
                      strokeDasharray: RING_CIRCUMFERENCE,
                      strokeDashoffset: RING_CIRCUMFERENCE * (1 - score / 10),
                      stroke: scoreColor(score),
                    }
                  : undefined
              }
            />
            <text x="40" y="45" className="ring-value font-mono" data-testid="feedback-score">
              {feedback ? score.toFixed(1) : '0'}
            </text>
          </svg>
        </div>
        <div className="score-bars">
          <ScoreBar label="Relevance" value={feedback?.relevanceScore} />
          <ScoreBar label="Clarity" value={feedback?.clarityScore} />
          <ScoreBar label={third.name} value={feedback ? third.value : undefined} />
        </div>
      </div>
      <div className="feedback-comment">{feedback?.shortComment}</div>
      <div className="feedback-improvements card-dark p-3 mt-2">
        <div className="text-amber small mb-1">
          <Icon name="lightbulb" /> To improve
        </div>
        <div className="small">{feedback?.improvements}</div>
      </div>
    </aside>
  );
}

function ScoreBar({ label, value }: { label: string; value: number | undefined }) {
  return (
    <div className="score-bar-row">
      <span className="text-secondary small">{label}</span>
      <div className="mini-bar">
        <div className="mini-fill" style={value === undefined ? undefined : { width: barWidth(value) }} />
      </div>
      <span className="font-mono small">{value === undefined ? '0' : value.toFixed(1)}</span>
    </div>
  );
}

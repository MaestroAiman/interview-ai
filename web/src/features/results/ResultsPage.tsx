import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Link, useParams } from 'react-router';
import { ApiError } from '../../api/client';
import { getSessionDetails } from '../../api/endpoints/history';
import { queryKeys } from '../../api/queryKeys';
import type { InterviewSession } from '../../api/types';
import { CriteriaBar } from '../../components/ui/CriteriaBar';
import { EmptyState } from '../../components/ui/EmptyState';
import { Icon } from '../../components/ui/Icon';
import { MiniBar } from '../../components/ui/MiniBar';
import { QueryError } from '../../components/ui/QueryError';
import { Spinner } from '../../components/ui/Spinner';
import { activate } from '../../lib/activate';
import { difficultyLabel, typeLabel } from '../../lib/constants';
import { feedbackThirdCriterion, sessionThirdCriterion } from '../../lib/criteria';
import { formatScore, twoDigits } from '../../lib/format';
import { breakdown, type BreakdownRow } from './breakdown';

/** Copie de results.xhtml ; GET /api/history/:id/details (propriété vérifiée par le serveur, E10). */
export function ResultsPage() {
  const { sessionId = '' } = useParams();
  const { data, error, isPending } = useQuery({
    queryKey: queryKeys.details(sessionId),
    queryFn: () => getSessionDetails(sessionId),
  });
  const session = data?.session;

  return (
    <>
      <div className="page-header">
        <div>
          <h2 className="page-title">Session Results</h2>
          {session && (
            <p className="page-subtitle">
              {session.position} · {typeLabel(session.type)} · {difficultyLabel(session.difficulty)}
            </p>
          )}
        </div>
        <Link to="/setup" className="btn-primary-custom">
          New Session <Icon name="arrow-right" />
        </Link>
      </div>

      {isPending && <Spinner />}
      {error &&
        (error instanceof ApiError && (error.status === 404 || error.status === 403) ? (
          <EmptyState icon="exclamation-triangle">
            <p>Session not found.</p>
          </EmptyState>
        ) : (
          <QueryError error={error} />
        ))}

      {data && session && (
        <>
          <ScoreCard session={session} rows={breakdown(data)} />
          {hasSummary(session) && <SummaryCard session={session} />}
          <AnswerBreakdown rows={breakdown(data)} />
        </>
      )}
    </>
  );
}

function ScoreCard({ session, rows }: { session: InterviewSession; rows: BreakdownRow[] }) {
  const third = sessionThirdCriterion(
    session.sentimentAvg,
    rows.map((r) => r.feedback),
  );
  return (
    <div className="card-dark mb-4">
      <div className="row g-0">
        <div className="col-md-5 d-flex align-items-center gap-4 p-4 score-card-left">
          <div className="score-ring-wrap">
            <svg viewBox="0 0 120 120" width="112" height="112" aria-hidden="true">
              <circle cx="60" cy="60" r="52" className="score-ring-lg-track" />
              <circle
                cx="60"
                cy="60"
                r="52"
                className="score-ring-lg-fill"
                style={{ strokeDasharray: `${session.overallScore * 32.67} 326.7` }}
              />
            </svg>
            <span className="score-ring-value font-mono" data-testid="overall-score">
              {formatScore(session.overallScore)}
            </span>
          </div>
          <div>
            <div className="stat-cell-label">
              <Icon name="star" /> Overall Score
            </div>
            <div className="stat-cell-sub mt-2">Out of 10, across all questions</div>
          </div>
        </div>
        <div className="col-md-7 p-4">
          <div className="stat-cell-label mb-3">Criteria</div>
          <div className="d-flex flex-column gap-2">
            <CriteriaBar name="Relevance" value={session.relevanceAvg} />
            <CriteriaBar name="Clarity" value={session.clarityAvg} />
            <CriteriaBar name={third.name} value={third.value} />
          </div>
        </div>
      </div>
    </div>
  );
}

const hasSummary = (s: InterviewSession): boolean =>
  !!s.globalAssessment ||
  !!s.readinessLevel ||
  s.topStrengths.length > 0 ||
  s.priorityImprovements.length > 0 ||
  s.recommendedResources.length > 0;

const READINESS: Record<string, string> = {
  ready: 'Ready',
  almost_ready: 'Almost ready',
  not_ready: 'Not ready yet',
};

/** Synthèse de fin de session (écart E4), déjà produite par l'IA et visible sur Android. */
function SummaryCard({ session }: { session: InterviewSession }) {
  const readiness = session.readinessLevel;
  return (
    <div className="card-dark p-4 mb-4">
      <div className="section-header">
        <h4>Session Summary</h4>
        {readiness && (
          <span className={`badge ${readiness === 'ready' ? 'badge-completed' : 'badge-in-progress'}`}>
            {READINESS[readiness] ?? readiness}
          </span>
        )}
      </div>
      {session.globalAssessment && <p className="summary-assessment">{session.globalAssessment}</p>}
      <div className="summary-columns">
        <SummaryList title="Top strengths" className="text-electric-blue" items={session.topStrengths} />
        <SummaryList
          title="Priority improvements"
          className="text-amber"
          items={session.priorityImprovements}
        />
        <SummaryList
          title="Recommended resources"
          className="text-secondary"
          items={session.recommendedResources}
        />
      </div>
    </div>
  );
}

function SummaryList({ title, className, items }: { title: string; className: string; items: string[] }) {
  if (items.length === 0) return <div />;
  return (
    <div>
      <div className={`small mb-2 ${className}`}>{title}</div>
      <ul className="summary-list">
        {items.map((item) => (
          <li key={item}>{item}</li>
        ))}
      </ul>
    </div>
  );
}

function AnswerBreakdown({ rows }: { rows: BreakdownRow[] }) {
  return (
    <div className="card-dark">
      <div className="section-header p-3 px-4 answer-breakdown-header">
        <h4 className="m-0">Answer Breakdown</h4>
      </div>
      {rows.length === 0 ? (
        <EmptyState>
          <p>No feedback recorded for this session.</p>
        </EmptyState>
      ) : (
        rows.map((row, i) => <AnswerRow key={row.feedback.id} row={row} number={i + 1} />)
      )}
    </div>
  );
}

function AnswerRow({ row, number }: { row: BreakdownRow; number: number }) {
  const [open, setOpen] = useState(false);
  const { feedback, question, answerText } = row;
  const third = feedbackThirdCriterion(feedback);
  return (
    <>
      <div className="answer-row" aria-expanded={open} {...activate(() => setOpen((o) => !o))}>
        <span className="answer-row-index">{twoDigits(number)}</span>
        <span>Question {number}</span>
        <MiniBar score={feedback.overallScore} />
        <span className="answer-row-score">{feedback.formattedOverallScore}</span>
        <Icon name="chevron-right" className="answer-row-chevron" />
      </div>
      <div className={`answer-row-detail${open ? '' : ' d-none'}`}>
        {question && (
          <>
            <p className="text-secondary small mb-1">Question:</p>
            <p className="mb-3">{question.content}</p>
          </>
        )}
        <p className="text-secondary small mb-1">Your answer:</p>
        <p className="mb-3">{answerText}</p>
        <div className="row g-2 mb-3">
          <div className="col-4">
            <div className="small text-secondary">Relevance</div>
            <div className="font-mono">{feedback.formattedRelevanceScore}/10</div>
          </div>
          <div className="col-4">
            <div className="small text-secondary">Clarity</div>
            <div className="font-mono">{feedback.formattedClarityScore}/10</div>
          </div>
          <div className="col-4">
            <div className="small text-secondary">{third.name}</div>
            <div className="font-mono">
              {third.name === 'Sentiment' ? feedback.formattedSentimentScore : formatScore(third.value)}/10
            </div>
          </div>
        </div>
        <div className="mb-2">
          <span className="text-electric-blue small">Strengths: </span>
          <span className="small">{feedback.strengths}</span>
        </div>
        <div className="mb-2">
          <span className="text-amber small">Improvements: </span>
          <span className="small">{feedback.improvements}</span>
        </div>
        <div>
          <span className="text-secondary small">Suggested answer: </span>
          <span className="small">{feedback.suggestedAnswer}</span>
        </div>
      </div>
    </>
  );
}

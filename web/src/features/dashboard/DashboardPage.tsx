import { useMemo, useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Link } from 'react-router';
import { getDashboard } from '../../api/endpoints/dashboard';
import { queryKeys } from '../../api/queryKeys';
import type { InterviewSession } from '../../api/types';
import { useCurrentUser } from '../../auth/currentUser';
import { ChartCanvas } from '../../components/charts/ChartCanvas';
import { dashboardLineConfig } from '../../components/charts/configs';
import { EmptyState } from '../../components/ui/EmptyState';
import { Icon } from '../../components/ui/Icon';
import { MiniBar } from '../../components/ui/MiniBar';
import { QueryError } from '../../components/ui/QueryError';
import { Spinner } from '../../components/ui/Spinner';
import { typeLabel } from '../../lib/constants';
import { formatDate, javaFloat } from '../../lib/format';

type Range = '5' | '10' | 'all';
const RANGES: { value: Range; label: string }[] = [
  { value: '5', label: 'Last 5' },
  { value: '10', label: 'Last 10' },
  { value: 'all', label: 'All' },
];

const QUICK_START = [
  { type: 'TECHNICAL', icon: 'code-slash', title: 'Technical', sub: 'Algorithms, architecture, tools' },
  { type: 'HR', icon: 'chat-square-text', title: 'HR', sub: 'Motivation, behavior, soft skills' },
  { type: 'DOMAIN', icon: 'briefcase', title: 'Domain', sub: 'Practical cases for the role' },
] as const;

/** Les N sessions les plus récentes de la série chronologique (E5 : le legacy prenait les N premières). */
function sliceRange<T>(values: T[], range: Range): T[] {
  return range === 'all' ? values : values.slice(-Number(range));
}

/** Copie de dashboard.xhtml ; données W1 (GET /api/dashboard?tz=). */
export function DashboardPage() {
  const { user } = useCurrentUser();
  const { data, error, isPending } = useQuery({
    queryKey: queryKeys.dashboard,
    queryFn: () => getDashboard(),
  });
  const [range, setRange] = useState<Range>('all');

  const chartConfig = useMemo(() => {
    if (!data || data.chart.scores.length === 0) return null;
    return dashboardLineConfig(sliceRange(data.chart.labels, range), sliceRange(data.chart.scores, range));
  }, [data, range]);

  return (
    <>
      <div className="page-header">
        <div>
          <h2 className="page-title">Good day, {user?.name}</h2>
          <p className="page-subtitle">Ready to practice today?</p>
        </div>
        <Link to="/setup" className="btn-primary-custom">
          New Interview <Icon name="arrow-right" />
        </Link>
      </div>

      {error && <QueryError error={error} />}
      {isPending && <Spinner />}

      {data && (
        <>
          <div className="card-dark stat-row mb-4">
            <div className="stat-cell">
              <div className="stat-cell-label">
                <Icon name="collection" /> Sessions
              </div>
              <div className="stat-cell-value font-mono">{data.totalSessions}</div>
              <div className="stat-cell-sub">All time</div>
            </div>
            <div className="stat-cell">
              <div className="stat-cell-label">
                <Icon name="star" /> Average Score
              </div>
              <div className="stat-cell-value font-mono">
                {data.averageScoreFormatted}
                <span className="unit"> / 10</span>
              </div>
              <div className="stat-cell-sub">Across all sessions</div>
            </div>
            <div className="stat-cell">
              <div className="stat-cell-label">
                <Icon name="trophy" /> Best Type
              </div>
              <div className="stat-cell-value">{data.bestType}</div>
              <div className="stat-cell-sub">Strongest category</div>
            </div>
            <div className="stat-cell">
              <div className="stat-cell-label">
                <Icon name="fire" /> Day Streak
              </div>
              <div className="stat-cell-value font-mono">{data.streakDays}</div>
              <div className="stat-cell-sub">Keep it going</div>
            </div>
          </div>

          <div className="row g-3 mb-4">
            <div className="col-lg-7">
              <div className="card-dark p-4 h-100">
                <div className="d-flex justify-content-between align-items-center mb-3">
                  <h4 className="m-0">Progress</h4>
                  <div className="pill-tabs" role="group" aria-label="Chart range">
                    {RANGES.map((r) => (
                      <button
                        key={r.value}
                        type="button"
                        className={`pill-tab${range === r.value ? ' active' : ''}`}
                        aria-pressed={range === r.value}
                        onClick={() => setRange(r.value)}
                      >
                        {r.label}
                      </button>
                    ))}
                  </div>
                </div>
                {data.recentSessions.length === 0 ? (
                  <p className="text-secondary small m-0">
                    Complete a few sessions to see your score trend here.
                  </p>
                ) : (
                  <div className="chart-container-fixed">
                    <ChartCanvas config={chartConfig} aria-label="Score trend" role="img" />
                  </div>
                )}
              </div>
            </div>
            <div className="col-lg-5">
              <div className="card-dark p-4 h-100">
                <h4 className="mb-3">Quick Start</h4>
                {QUICK_START.map((q, i) => (
                  <Link
                    key={q.type}
                    to={`/setup?type=${q.type}`}
                    className={`quick-start-row${i === 0 ? ' active' : ''}`}
                  >
                    <Icon name={q.icon} className="row-icon" />
                    <div className="quick-start-row-body">
                      <div className="quick-start-row-title">{q.title}</div>
                      <div className="quick-start-row-sub">{q.sub}</div>
                    </div>
                    {i === 0 && <Icon name="check2" className="row-check" />}
                  </Link>
                ))}
              </div>
            </div>
          </div>

          <div className="card-dark p-4">
            <div className="section-header">
              <h4>Recent Sessions</h4>
              <Link to="/history" className="see-all-link">
                See all
              </Link>
            </div>
            {data.recentSessions.length === 0 ? (
              <EmptyState icon="bullseye">
                <p>No sessions yet. Start your first interview!</p>
                <Link to="/setup" className="btn-primary-custom">
                  Get Started
                </Link>
              </EmptyState>
            ) : (
              <RecentSessionsTable sessions={data.recentSessions} />
            )}
          </div>
        </>
      )}
    </>
  );
}

function RecentSessionsTable({ sessions }: { sessions: InterviewSession[] }) {
  return (
    <div className="table-responsive">
      <table className="table-dark-custom">
        <thead>
          <tr>
            <th>Position</th>
            <th>Type</th>
            <th>Date</th>
            <th>Score</th>
            <th>
              <span className="visually-hidden">Actions</span>
            </th>
          </tr>
        </thead>
        <tbody>
          {sessions.map((s) => (
            <tr key={s.id}>
              <td className="font-display">{s.position}</td>
              <td className="text-secondary">{typeLabel(s.type)}</td>
              <td className="font-mono text-secondary">{formatDate(s.startedAt)}</td>
              <td>
                <div className="d-flex align-items-center gap-2">
                  <span className="font-mono">{javaFloat(s.overallScore)}</span>
                  <MiniBar score={s.overallScore} />
                </div>
              </td>
              <td>
                <Link to={`/results/${s.id}`}>Review</Link>
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { Link, useSearchParams } from 'react-router';
import { getHistory } from '../../api/endpoints/history';
import { queryKeys } from '../../api/queryKeys';
import { EmptyState } from '../../components/ui/EmptyState';
import { Icon } from '../../components/ui/Icon';
import { QueryError } from '../../components/ui/QueryError';
import { Spinner } from '../../components/ui/Spinner';
import { difficultyLabel, typeLabel } from '../../lib/constants';
import { formatDate } from '../../lib/format';

/** Copie de history.xhtml, paginée par 20 (écart E8) ; la page courante est dans l'URL (?page=, à partir de 1). */
export function HistoryPage() {
  const [params, setParams] = useSearchParams();
  const page = Math.max(0, (Number(params.get('page')) || 1) - 1);
  const { data, error, isPending } = useQuery({
    queryKey: queryKeys.history(page),
    queryFn: () => getHistory(page),
    placeholderData: keepPreviousData,
  });
  const goTo = (p: number) => setParams(p > 0 ? { page: String(p + 1) } : {});

  return (
    <>
      <div className="page-header">
        <h2 className="page-title">Session History</h2>
        <Link to="/setup" className="btn-primary-custom">
          <Icon name="plus-circle" /> New Session
        </Link>
      </div>

      <div className="card-dark p-4">
        {error && <QueryError error={error} />}
        {isPending && <Spinner />}
        {data && data.totalElements === 0 && (
          <EmptyState icon="clock-history">
            <p>No sessions yet. Start your first interview!</p>
            <Link to="/setup" className="btn-primary-custom">
              Get Started
            </Link>
          </EmptyState>
        )}
        {data && data.totalElements > 0 && (
          <>
            <div className="table-responsive">
              <table className="table-dark-custom">
                <thead>
                  <tr>
                    <th>Position</th>
                    <th>Type</th>
                    <th>Difficulty</th>
                    <th>Questions</th>
                    <th>Status</th>
                    <th>Score</th>
                    <th>Date</th>
                    <th>
                      <span className="visually-hidden">Actions</span>
                    </th>
                  </tr>
                </thead>
                <tbody>
                  {data.sessions.map((s) => {
                    const completed = s.status === 'COMPLETED';
                    return (
                      <tr key={s.id}>
                        <td className="font-display">{s.position}</td>
                        <td className="text-secondary">{typeLabel(s.type)}</td>
                        <td>{difficultyLabel(s.difficulty)}</td>
                        <td className="font-mono">{s.questionCount}</td>
                        <td>
                          {completed ? (
                            <span className="badge badge-completed">Completed</span>
                          ) : (
                            <span className="badge badge-in-progress">In Progress</span>
                          )}
                        </td>
                        <td>
                          {completed ? (
                            <span className="score-badge">{s.formattedOverallScore}/10</span>
                          ) : (
                            <span className="text-secondary">—</span>
                          )}
                        </td>
                        <td className="font-mono text-secondary">{formatDate(s.startedAt)}</td>
                        <td>
                          {completed ? (
                            <Link to={`/results/${s.id}`}>
                              <Icon name="eye" /> Review
                            </Link>
                          ) : (
                            <Link to={`/session/${s.id}`}>
                              <Icon name="play-circle" /> Resume
                            </Link>
                          )}
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
            {data.totalPages > 1 && (
              <nav className="history-pager" aria-label="History pages">
                <button
                  type="button"
                  className="btn-secondary-custom"
                  disabled={page === 0}
                  onClick={() => goTo(page - 1)}
                >
                  ← Previous
                </button>
                <span className="history-pager-info">
                  Page {page + 1} / {data.totalPages}
                </span>
                <button
                  type="button"
                  className="btn-secondary-custom"
                  disabled={page + 1 >= data.totalPages}
                  onClick={() => goTo(page + 1)}
                >
                  Next →
                </button>
              </nav>
            )}
          </>
        )}
      </div>
    </>
  );
}

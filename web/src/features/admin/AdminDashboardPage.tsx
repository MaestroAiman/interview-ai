import { useMemo, useState } from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { Link } from 'react-router';
import { deleteSession, getAdminDashboard } from '../../api/endpoints/admin';
import { queryKeys } from '../../api/queryKeys';
import type { AdminSessionRow } from '../../api/types';
import { EmptyState } from '../../components/ui/EmptyState';
import { Icon } from '../../components/ui/Icon';
import { QueryError } from '../../components/ui/QueryError';
import { Spinner } from '../../components/ui/Spinner';
import { TypeBadge } from '../../components/ui/TypeBadge';
import { difficultyLabel } from '../../lib/constants';
import { formatDate, formatScore } from '../../lib/format';
import { errorMessage } from '../auth/errorMessage';
import { DELETE_SESSION_CONFIRM } from './messages';

type SortField = 'userId' | 'startedAt';

/** Tri d'AdminBean : par défaut startedAt décroissant ; cliquer sur User ID alterne asc/desc. */
function sortSessions(rows: AdminSessionRow[], field: SortField, ascending: boolean): AdminSessionRow[] {
  const key = (r: AdminSessionRow) => (field === 'userId' ? r.userId : r.startedAt) ?? '';
  const sorted = [...rows].sort((a, b) => key(a).localeCompare(key(b)));
  return ascending ? sorted : sorted.reverse();
}

/** Copie de admin/dashboard.xhtml. */
export function AdminDashboardPage() {
  const queryClient = useQueryClient();
  const { data, error, isPending } = useQuery({
    queryKey: queryKeys.adminDashboard,
    queryFn: getAdminDashboard,
  });
  const [sort, setSort] = useState<{ field: SortField; ascending: boolean }>({
    field: 'startedAt',
    ascending: false,
  });
  const [deleteError, setDeleteError] = useState<string | null>(null);

  const sessions = useMemo(
    () => (data ? sortSessions(data.sessions, sort.field, sort.ascending) : []),
    [data, sort],
  );

  const sortBy = (field: SortField) =>
    setSort((s) => (s.field === field ? { field, ascending: !s.ascending } : { field, ascending: true }));

  const remove = async (sessionId: string) => {
    if (!window.confirm(DELETE_SESSION_CONFIRM)) return;
    try {
      await deleteSession(sessionId);
      setDeleteError(null);
    } catch (e) {
      setDeleteError(`Failed to delete session: ${errorMessage(e, 'Network error')}`);
    }
    await queryClient.invalidateQueries({ queryKey: queryKeys.adminDashboard });
  };

  return (
    <>
      <div className="page-header">
        <h2 className="page-title">
          <Icon name="shield-check" className="text-electric-blue" /> Admin Dashboard
        </h2>
      </div>

      {error && <QueryError error={error} />}
      {isPending && <Spinner />}

      {data && (
        <>
          <div className="stats-grid admin-stats-grid">
            <div className="card-dark p-4 text-center">
              <div className="stat-number admin-stat-number">{data.totalUsers}</div>
              <div className="text-secondary">Total Users</div>
            </div>
            <div className="card-dark p-4 text-center">
              <div className="stat-number admin-stat-number admin-stat-completed">{data.completedCount}</div>
              <div className="text-secondary">Completed</div>
            </div>
            <div className="card-dark p-4 text-center">
              <div className="stat-number admin-stat-number admin-stat-in-progress">
                {data.inProgressCount}
              </div>
              <div className="text-secondary">In Progress</div>
            </div>
            <div className="card-dark p-4 text-center">
              <div className="stat-number admin-stat-number admin-stat-avg">
                {data.platformAvgScore > 0 ? formatScore(data.platformAvgScore) : '—'}
              </div>
              <div className="text-secondary">Avg Score</div>
            </div>
          </div>

          <div className="card-dark p-4">
            <h4 className="mb-3">All Sessions</h4>
            {deleteError && (
              <div className="alert-error mb-3" role="alert">
                {deleteError}
              </div>
            )}
            {sessions.length === 0 ? (
              <EmptyState>
                <p>No sessions in the system yet.</p>
              </EmptyState>
            ) : (
              <div className="table-responsive">
                <table className="table-dark-custom">
                  <thead>
                    <tr>
                      <th
                        aria-sort={
                          sort.field === 'userId' ? (sort.ascending ? 'ascending' : 'descending') : 'none'
                        }
                      >
                        <button
                          type="button"
                          className="sort-link btn-reset"
                          onClick={() => sortBy('userId')}
                        >
                          User ID
                          {sort.field === 'userId' && (
                            <Icon name={sort.ascending ? 'arrow-up' : 'arrow-down'} className="ms-1" />
                          )}
                        </button>
                      </th>
                      <th>Position</th>
                      <th>Type</th>
                      <th>Difficulty</th>
                      <th>Score</th>
                      <th>Status</th>
                      <th>Started</th>
                      <th>Review</th>
                      <th>
                        <span className="visually-hidden">Delete</span>
                      </th>
                    </tr>
                  </thead>
                  <tbody>
                    {sessions.map((s) => {
                      const completed = s.status === 'COMPLETED';
                      return (
                        <tr key={s.id}>
                          <td className="font-mono text-secondary" title={s.userId}>
                            {s.userId.substring(0, 8)}…
                          </td>
                          <td className="font-display">{s.position}</td>
                          <td>
                            <TypeBadge type={s.type} />
                          </td>
                          <td>{difficultyLabel(s.difficulty)}</td>
                          <td>
                            <span className="score-badge">
                              {completed ? formatScore(s.overallScore) : '—'}/10
                            </span>
                          </td>
                          <td>{s.status}</td>
                          <td className="font-mono text-secondary">{formatDate(s.startedAt)}</td>
                          <td>
                            {completed ? (
                              <Link to={`/results/${s.id}`} className="btn-primary-custom btn-sm">
                                <Icon name="eye" /> Review
                              </Link>
                            ) : (
                              <span className="text-secondary">—</span>
                            )}
                          </td>
                          <td>
                            <button
                              type="button"
                              className="btn-danger-small"
                              onClick={() => void remove(s.id)}
                            >
                              Delete
                            </button>
                          </td>
                        </tr>
                      );
                    })}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        </>
      )}
    </>
  );
}

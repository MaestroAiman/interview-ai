import { useMemo } from 'react';
import { useQuery } from '@tanstack/react-query';
import { getProgress } from '../../api/endpoints/dashboard';
import { queryKeys } from '../../api/queryKeys';
import { ChartCanvas } from '../../components/charts/ChartCanvas';
import { progressBarConfig, progressLineConfig } from '../../components/charts/configs';
import { QueryError } from '../../components/ui/QueryError';

/** Copie de progress.xhtml ; données W2 (sessions COMPLETED, « Session 1..n » dans l'ordre chronologique). */
export function ProgressPage() {
  const { data, error } = useQuery({ queryKey: queryKeys.progress, queryFn: getProgress });

  const [line, bar] = useMemo(() => {
    if (!data || data.scores.length === 0) return [null, null];
    return [progressLineConfig(data.labels, data.scores), progressBarConfig(data.labels, data.scores)];
  }, [data]);

  return (
    <>
      <div className="page-header">
        <div>
          <h2 className="page-title">Your Progress</h2>
          <p className="page-subtitle">Track your improvement over time</p>
        </div>
      </div>

      {error && <QueryError error={error} />}

      <div className="card-dark p-4 mb-4">
        <h5 className="mb-3">Score Trend</h5>
        <ChartCanvas config={line} height={120} role="img" aria-label="Score trend" />
      </div>

      <div className="card-dark p-4">
        <h5 className="mb-3">Sessions Overview</h5>
        <ChartCanvas config={bar} height={120} role="img" aria-label="Sessions overview" />
      </div>
    </>
  );
}

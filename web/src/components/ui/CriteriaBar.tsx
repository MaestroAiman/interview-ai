import { barWidth, formatScore } from '../../lib/format';

export function CriteriaBar({ name, value }: { name: string; value: number }) {
  return (
    <div className="criteria-bar-row">
      <span className="criteria-name">{name}</span>
      <span className="criteria-bar">
        <span className="criteria-bar-fill" style={{ width: barWidth(value) }} />
      </span>
      <span className="criteria-value">{formatScore(value)}</span>
    </div>
  );
}

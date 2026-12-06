import { barWidth } from '../../lib/format';

/** Mini-barre de score (dashboard, résultats) : largeur = score × 10 %. */
export function MiniBar({ score }: { score: number }) {
  return (
    <span className="mini-bar">
      <span className="mini-bar-fill" style={{ width: barWidth(score) }} />
    </span>
  );
}

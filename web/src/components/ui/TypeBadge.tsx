import { typeInfo } from '../../lib/constants';

/** Badge de type de l'administration : emoji et libellé (badge-technical / hr / domain). */
export function TypeBadge({ type }: { type: string }) {
  const info = typeInfo(type);
  return (
    <span className={`badge ${info?.badge ?? `badge-${type.toLowerCase()}`}`}>
      {info ? `${info.emoji} ${info.label}` : type}
    </span>
  );
}

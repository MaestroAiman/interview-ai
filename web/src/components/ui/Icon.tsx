/** Icône Bootstrap Icons (police), même balisage que le legacy : <i class="bi bi-…">. */
export function Icon({ name, className }: { name: string; className?: string }) {
  return <i className={`bi bi-${name}${className ? ` ${className}` : ''}`} aria-hidden="true" />;
}

/** spinner-border de Bootstrap, avec un libellé pour les lecteurs d'écran. */
export function Spinner({ small, label = 'Loading' }: { small?: boolean; label?: string }) {
  return (
    <span className={`spinner-border${small ? ' spinner-border-sm' : ''}`} role="status" aria-label={label} />
  );
}

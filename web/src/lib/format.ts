// Formats d'affichage (§7.9).

/** `%.1f` du legacy. */
export const formatScore = (value: number | null | undefined): string => (value ?? 0).toFixed(1);

/** Float Java affiché brut par JSF (`7.0`, `7.25`) : un entier garde sa décimale. */
export const javaFloat = (value: number): string =>
  Number.isInteger(value) ? value.toFixed(1) : String(value);

const DATE_FORMAT = new Intl.DateTimeFormat('en-GB', { dateStyle: 'medium', timeStyle: 'short' });

/** Date lisible (écart E9 : le legacy affichait la chaîne ISO brute). */
export function formatDate(iso: string | null | undefined): string {
  if (!iso) return '—';
  const date = new Date(iso);
  return Number.isNaN(date.getTime()) ? iso : DATE_FORMAT.format(date);
}

export const durationEstimate = (questionCount: number): string => `~${questionCount * 2} minutes`;

/** Couleur d'un score sur 10 : vert à partir de 7, ambre à partir de 5, rose sinon. */
export const scoreColor = (score: number): string =>
  score >= 7 ? '#10B981' : score >= 5 ? '#F59E0B' : '#F43F5E';

/** Largeur d'une barre pour un score sur 10, bornée à [0, 100] %. */
export const barWidth = (score: number | null | undefined): string =>
  `${Math.max(0, Math.min(100, (score ?? 0) * 10))}%`;

/** Index sur deux chiffres (`01`, `02`… puis `10`). */
export const twoDigits = (n: number): string => (n < 10 ? `0${n}` : String(n));

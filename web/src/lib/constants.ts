// Libellés et icônes des enums du legacy (InterviewType, Difficulty) et constantes d'écran (§7.9).
import type { Difficulty, InterviewType } from '../api/types';

export interface InterviewTypeInfo {
  value: InterviewType;
  label: string;
  emoji: string;
  icon: string;
  badge: string;
}

export const INTERVIEW_TYPES: readonly InterviewTypeInfo[] = [
  { value: 'TECHNICAL', label: 'Technical', emoji: '💻', icon: 'code-slash', badge: 'badge-technical' },
  { value: 'HR', label: 'Human Resources', emoji: '🤝', icon: 'chat-square-text', badge: 'badge-hr' },
  { value: 'DOMAIN', label: 'Domain Specific', emoji: '📊', icon: 'briefcase', badge: 'badge-domain' },
];

export interface DifficultyInfo {
  value: Difficulty;
  label: string;
  description: string;
}

export const DIFFICULTIES: readonly DifficultyInfo[] = [
  { value: 'JUNIOR', label: 'Junior', description: 'Entry level position, 0-2 years experience' },
  { value: 'MID', label: 'Mid-level', description: 'Intermediate position, 2-5 years experience' },
  { value: 'SENIOR', label: 'Senior', description: 'Senior position, 5+ years experience' },
];

export const QUICK_POSITIONS = [
  'Software Engineer',
  'Data Scientist',
  'Product Manager',
  'DevOps Engineer',
  'UX Designer',
] as const;

/** Durée d'une question dans la session (parité ; estimatedDurationSeconds est au backlog). */
export const SESSION_TIMER_SECONDS = 60;

export const isInterviewType = (value: unknown): value is InterviewType =>
  INTERVIEW_TYPES.some((t) => t.value === value);

export const isDifficulty = (value: unknown): value is Difficulty =>
  DIFFICULTIES.some((d) => d.value === value);

export const typeInfo = (value: string): InterviewTypeInfo | undefined =>
  INTERVIEW_TYPES.find((t) => t.value === value);

/** Libellé du type (`type.label`), ou la valeur brute si elle est inconnue. */
export const typeLabel = (value: string): string => typeInfo(value)?.label ?? value;

export const difficultyLabel = (value: string): string =>
  DIFFICULTIES.find((d) => d.value === value)?.label ?? value;

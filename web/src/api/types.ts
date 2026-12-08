// Types d'API : alias lisibles sur src/api/schema.d.ts, généré depuis backend/docs/openapi.yaml
// (`npm run api:types`). Le backend sérialise toujours tous les champs, mais certains valent null
// (§4.2 : endedAt d'une session en cours, champs de synthèse absents…) : les pages le gèrent au cas par cas.
import type { components } from './schema';

type Schemas = components['schemas'];

/** Rend nullables les champs que le backend peut sérialiser à null (§4.2). */
type Nullable<T, K extends keyof T> = Omit<T, K> & { [P in K]: T[P] | null };

export type AuthResponse = Schemas['AuthResponse'];
export type LoginRequest = Schemas['LoginRequest'];
export type RegisterRequest = Schemas['RegisterRequest'];
export type ProfileResponse = Schemas['ProfileResponse'];
export type UpdateProfileRequest = Schemas['UpdateProfileRequest'];
export type MessageResponse = Schemas['MessageResponse'];

export type InterviewSession = Nullable<
  Schemas['InterviewSessionJson'],
  'endedAt' | 'globalAssessment' | 'readinessLevel' | 'startedAt'
>;
export type Question = Nullable<Schemas['QuestionJson'], 'category' | 'aiDifficulty'>;
export type Answer = Schemas['AnswerJson'];
export type Feedback = Nullable<
  Schemas['FeedbackJson'],
  | 'answerText'
  | 'strengths'
  | 'improvements'
  | 'suggestedAnswer'
  | 'shortComment'
  | 'levelAssessment'
  | 'positivePoints'
  | 'improvementPoints'
  | 'concreteAdvice'
  | 'exampleAnswer'
  | 'nextDifficulty'
>;
export type SessionSummary = Nullable<Schemas['SessionSummaryJson'], 'globalAssessment' | 'readinessLevel'>;
export type StartSessionRequest = Schemas['StartSessionRequest'];
export interface StartSessionResponse {
  sessionId: string;
  firstQuestion: Question;
}
export type SubmitAnswerRequest = Schemas['SubmitAnswerRequest'];
export interface AnswerFeedbackResponse {
  feedback: Feedback;
  nextQuestion: Question | null;
  sessionSummary: SessionSummary | null;
}
export interface SessionStateResponse {
  session: InterviewSession;
  questions: Question[];
  answers: Answer[];
  feedbacks: Feedback[];
  totalQuestions: number;
  answeredCount: number;
}
export type HistoryPage = Omit<Schemas['HistoryPageResponse'], 'sessions'> & { sessions: InterviewSession[] };
export interface HistoryDetails {
  session: InterviewSession;
  questions: Question[];
  answers: Answer[];
  feedbacks: Feedback[];
}
export type CvAnalysis = Schemas['CvAnalysisResponse'];
export type HealthStatus = Schemas['HealthStatusResponse'];
export type UserDashboard = Omit<Schemas['UserDashboardResponse'], 'recentSessions'> & {
  recentSessions: InterviewSession[];
};
export type Progress = Schemas['ProgressResponse'];
export type AdminDashboard = Schemas['AdminDashboardResponse'];
export type AdminSessionRow = Nullable<Schemas['SessionRow'], 'startedAt'>;
export type UserAdmin = Nullable<Schemas['UserAdminResponse'], 'createdAt' | 'targetPosition'>;
export type AdminUserCreateRequest = Schemas['AdminUserCreateRequest'];
export type AdminUserUpdateRequest = Schemas['AdminUserUpdateRequest'];

export type Role = 'USER' | 'ADMIN';
export type AiProvider = 'ollama' | 'claude';
export type InterviewType = 'TECHNICAL' | 'HR' | 'DOMAIN';
export type Difficulty = 'JUNIOR' | 'MID' | 'SENIOR';
export type SessionStatus = 'IN_PROGRESS' | 'COMPLETED' | 'ABANDONED';

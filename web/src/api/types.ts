// Types d'API : alias lisibles sur src/api/schema.d.ts, généré depuis backend/docs/openapi.yaml
// (`npm run api:types`). Le backend sérialise toujours tous les champs, mais certains valent null
// (§4.2 : endedAt d'une session en cours, champs de synthèse absents…) : les pages le gèrent au cas par cas.
import type { components } from './schema';

type Schemas = components['schemas'];

export type AuthResponse = Schemas['AuthResponse'];
export type LoginRequest = Schemas['LoginRequest'];
export type RegisterRequest = Schemas['RegisterRequest'];
export type ProfileResponse = Schemas['ProfileResponse'];
export type UpdateProfileRequest = Schemas['UpdateProfileRequest'];
export type MessageResponse = Schemas['MessageResponse'];

export type InterviewSession = Schemas['InterviewSessionJson'];
export type Question = Schemas['QuestionJson'];
export type Answer = Schemas['AnswerJson'];
export type Feedback = Schemas['FeedbackJson'];
export type SessionSummary = Schemas['SessionSummaryJson'];
export type StartSessionRequest = Schemas['StartSessionRequest'];
export type StartSessionResponse = Schemas['StartSessionResponse'];
export type SubmitAnswerRequest = Schemas['SubmitAnswerRequest'];
export type AnswerFeedbackResponse = Schemas['AnswerFeedbackResponse'];
export type SessionStateResponse = Schemas['SessionStateResponse'];
export type HistoryPage = Schemas['HistoryPageResponse'];
export type HistoryDetails = Schemas['HistoryDetailsResponse'];
export type CvAnalysis = Schemas['CvAnalysisResponse'];
export type HealthStatus = Schemas['HealthStatusResponse'];
export type UserDashboard = Schemas['UserDashboardResponse'];
export type Progress = Schemas['ProgressResponse'];
export type AdminDashboard = Schemas['AdminDashboardResponse'];
export type AdminSessionRow = Schemas['SessionRow'];
export type UserAdmin = Schemas['UserAdminResponse'];
export type AdminUserCreateRequest = Schemas['AdminUserCreateRequest'];
export type AdminUserUpdateRequest = Schemas['AdminUserUpdateRequest'];

export type Role = 'USER' | 'ADMIN';
export type AiProvider = 'ollama' | 'claude';

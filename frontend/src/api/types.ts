export interface CandidateRequest {
  firstName: string;
  lastName: string;
  email: string;
  skills?: string[];
  experienceYears?: number;
  diplomaTitle?: string;
  diplomaInstitution?: string;
  diplomaYear?: number;
}

export interface Candidate extends CandidateRequest {
  id: number;
}

export interface OfferRequest {
  title: string;
  description?: string;
  requiredSkills?: string[];
  requiredExperienceYears?: number;
}

export interface Offer extends OfferRequest {
  id: number;
}

export type PublicOffer = Omit<Pick<Offer, "id" | "title" | "description" | "requiredSkills" | "requiredExperienceYears">, "requiredExperienceYears"> & {
  requiredExperienceYears?: number | null;
};

export interface PublicOffersPage {
  content: PublicOffer[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  hasNext: boolean;
}

export type PublicOfferSort = "TITLE_ASC" | "TITLE_DESC" | "EXPERIENCE_ASC" | "EXPERIENCE_DESC";

export const applicationStatuses = [
  "RECEIVED",
  "DIPLOMA_NOT_FOUND",
  "DIPLOMA_PENDING_VERIFICATION",
  "SCORING_PENDING",
  "SCORED",
  "ACCEPTED",
  "REJECTED",
] as const;

export type ApplicationStatus = (typeof applicationStatuses)[number];

export interface ApplicationRequest {
  candidateId: number;
  offerId: number;
}

export interface Application {
  id: number;
  candidateId: number;
  offerId: number;
  status: ApplicationStatus;
  submittedAt: string;
  score?: number | null;
  diplomaVerified: boolean;
  scoringCompleted: boolean;
  decidedAt: string | null;
  decidedBy: string | null;
  decisionComment: string | null;
}

export interface DecisionRequest {
  decision: "ACCEPTED" | "REJECTED";
  comment?: string;
}

export interface RankedApplication {
  applicationId: number;
  score: number;
  rank: number;
}

export interface HealthResponse {
  status: string;
}

export interface ErrorResponse {
  error: string;
}

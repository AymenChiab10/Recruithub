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

export type NewsCategory = "ANNONCE" | "CONSEIL" | "EVENEMENT" | "PLATEFORME";
export type NewsStatus = "DRAFT" | "PUBLISHED";
export interface NewsPost {
  id: number;
  title: string;
  summary: string;
  content: string;
  category: NewsCategory;
  pinned: boolean;
  publishedAt: string | null;
  authorName: string;
}
export interface NewsManagement extends NewsPost {
  status: NewsStatus;
  createdAt: string;
  updatedAt: string;
  authorId: string;
}
export interface NewsPage {
  content: NewsPost[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  hasNext: boolean;
}
export interface NewsUpsert {
  title: string;
  summary: string;
  content: string;
  category: NewsCategory;
  pinned: boolean;
}

export type PublicOfferSort = "TITLE_ASC" | "TITLE_DESC" | "EXPERIENCE_ASC" | "EXPERIENCE_DESC" | "recent" | "relevance" | "title";
export type JobBoardExperience = "0-1" | "2-4" | "5+";
export interface OfferFacets {
  skills: Array<{ skill: string; count: number }>;
  experience: Array<{ range: string; count: number }>;
}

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

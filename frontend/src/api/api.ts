import { jsonBody, publicRequest, request } from "./client";
import { routes } from "./routes";
import type {
  Application,
  ApplicationRequest,
  Candidate,
  CandidateRequest,
  DecisionRequest,
  HealthResponse,
  Offer,
  OfferRequest,
  RankedApplication,
  PublicOffer,
  PublicOfferSort,
  PublicOffersPage,
  NewsManagement,
  NewsPage,
  NewsPost,
  NewsUpsert,
  NewsCategory,
  NewsStatus,
  OfferFacets,
} from "./types";

export const api = {
  health: () => request<HealthResponse>(routes.health),
  candidates: () => request<Candidate[]>(routes.candidates),
  candidate: (id: number) => request<Candidate>(routes.candidate(id)),
  createCandidate: (data: CandidateRequest) =>
    request<Candidate>(routes.candidates, {
      method: "POST",
      body: jsonBody(data),
    }),
  updateCandidate: (id: number, data: CandidateRequest) =>
    request<Candidate>(routes.candidate(id), {
      method: "PUT",
      body: jsonBody(data),
    }),
  deleteCandidate: (id: number) =>
    request<void>(routes.candidate(id), { method: "DELETE" }),
  offers: () => request<Offer[]>(routes.offers),
  publicOffers: (params: { page: number; size: number; q?: string; sort: PublicOfferSort; skills?: string[]; minExperience?: number; maxExperience?: number }) => {
    const query = new URLSearchParams({ page: String(params.page), size: String(params.size), sort: params.sort });
    if (params.q) query.set("q", params.q);
    params.skills?.forEach((skill) => query.append("skills", skill));
    if (params.minExperience !== undefined) query.set("minExperience", String(params.minExperience));
    if (params.maxExperience !== undefined) query.set("maxExperience", String(params.maxExperience));
    return publicRequest<PublicOffersPage>(`${routes.publicOffers}?${query.toString()}`);
  },
  publicOfferFacets: () => publicRequest<OfferFacets>(routes.publicOfferFacets),
  publicOffer: (id: number) => publicRequest<PublicOffer>(routes.publicOffer(id)),
  similarOffers: (id: number) => publicRequest<PublicOffer[]>(routes.similarOffers(id)),
  publicNews: (params: { page: number; size: number; category?: NewsCategory; q?: string }) => {
    const query = new URLSearchParams({ page: String(params.page), size: String(params.size) });
    if (params.category) query.set("category", params.category);
    if (params.q) query.set("q", params.q);
    return publicRequest<NewsPage>(`${routes.publicNews}?${query}`);
  },
  publicNewsPost: (id: number) => publicRequest<NewsPost>(routes.publicNewsPost(id)),
  news: (filters?: { status?: NewsStatus; category?: NewsCategory }) => {
    const query = new URLSearchParams();
    if (filters?.status) query.set("status", filters.status);
    if (filters?.category) query.set("category", filters.category);
    return request<NewsManagement[]>(`${routes.news}${query.size ? `?${query}` : ""}`);
  },
  createNews: (data: NewsUpsert) => request<NewsManagement>(routes.news, { method: "POST", body: jsonBody(data) }),
  updateNews: (id: number, data: NewsUpsert) => request<NewsManagement>(routes.newsPost(id), { method: "PUT", body: jsonBody(data) }),
  publishNews: (id: number) => request<NewsManagement>(routes.publishNews(id), { method: "PUT" }),
  unpublishNews: (id: number) => request<NewsManagement>(routes.unpublishNews(id), { method: "PUT" }),
  deleteNews: (id: number) => request<void>(routes.newsPost(id), { method: "DELETE" }),
  offer: (id: number) => request<Offer>(routes.offer(id)),
  createOffer: (data: OfferRequest) =>
    request<Offer>(routes.offers, {
      method: "POST",
      body: jsonBody(data),
    }),
  updateOffer: (id: number, data: OfferRequest) =>
    request<Offer>(routes.offer(id), {
      method: "PUT",
      body: jsonBody(data),
    }),
  deleteOffer: (id: number) =>
    request<void>(routes.offer(id), { method: "DELETE" }),
  applications: () => request<Application[]>(routes.applications),
  application: (id: number) => request<Application>(routes.application(id)),
  createApplication: (data: ApplicationRequest) =>
    request<Application>(routes.applications, {
      method: "POST",
      body: jsonBody(data),
    }),
  deleteApplication: (id: number) =>
    request<void>(routes.application(id), { method: "DELETE" }),
  decideApplication: (id: number, data: DecisionRequest) =>
    request<Application>(routes.applicationDecision(id), {
      method: "PUT",
      body: jsonBody(data),
    }),
  ranking: (offerId: number) =>
    request<RankedApplication[]>(routes.ranking(offerId)),
};

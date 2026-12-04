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
  publicOffers: (params: { page: number; size: number; q?: string; sort: PublicOfferSort }) => {
    const query = new URLSearchParams({ page: String(params.page), size: String(params.size), sort: params.sort });
    if (params.q) query.set("q", params.q);
    return publicRequest<PublicOffersPage>(`${routes.publicOffers}?${query.toString()}`);
  },
  publicOffer: (id: number) => publicRequest<PublicOffer>(routes.publicOffer(id)),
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

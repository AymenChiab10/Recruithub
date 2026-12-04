const API_PREFIX = "/api/v1";

export const routes = {
  health: "/actuator/health",
  candidates: `${API_PREFIX}/candidates`,
  candidate: (id: number) => `${API_PREFIX}/candidates/${id}`,
  offers: `${API_PREFIX}/offers`,
  offer: (id: number) => `${API_PREFIX}/offers/${id}`,
  publicOffers: `${API_PREFIX}/public/offers`,
  publicOffer: (id: number) => `${API_PREFIX}/public/offers/${id}`,
  ranking: (offerId: number) => `${API_PREFIX}/offers/${offerId}/ranking`,
  applications: `${API_PREFIX}/candidatures`,
  application: (id: number) => `${API_PREFIX}/candidatures/${id}`,
  applicationDecision: (id: number) => `${API_PREFIX}/candidatures/${id}/decision`,
  interviews: `${API_PREFIX}/interviews`,
  interview: (id: number) => `${API_PREFIX}/interviews/${id}`,
  documents: `${API_PREFIX}/documents`,
  document: (id: string) => `${API_PREFIX}/documents/${id}`,
} as const;

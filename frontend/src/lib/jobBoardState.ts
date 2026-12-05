import type { JobBoardExperience, NewsCategory, PublicOfferSort } from "../api/types";

export type JobBoardTab = "offres" | "actualites";
export interface JobBoardState {
  q: string;
  skills: string[];
  exp: JobBoardExperience | "";
  sort: PublicOfferSort;
  page: number;
  tab: JobBoardTab;
  selected?: number;
  saved: boolean;
  category?: NewsCategory;
}
const experienceValues = new Set<JobBoardExperience>(["0-1", "2-4", "5+"]);
const sorts = new Set<PublicOfferSort>(["recent", "relevance", "title"]);

export function parseJobBoardState(params: URLSearchParams): JobBoardState {
  const q = (params.get("q") ?? "").trim().slice(0, 100);
  const skills = [...new Set(params.getAll("skills").map((item) => item.trim().slice(0, 50)).filter(Boolean))].slice(0, 10);
  const expValue = params.get("exp") ?? "";
  const pageValue = Number(params.get("page") ?? 0);
  const selectedValue = Number(params.get("selected"));
  const sortValue = params.get("sort") as PublicOfferSort | null;
  const tabValue = params.get("tab");
  const categoryValue = params.get("category") as NewsCategory | null;
  const validSort = sortValue !== null && sorts.has(sortValue);
  return {
    q,
    skills,
    exp: experienceValues.has(expValue as JobBoardExperience) ? expValue as JobBoardExperience : "",
    sort: validSort && (sortValue !== "relevance" || Boolean(q)) ? sortValue : q ? "relevance" : "recent",
    page: Number.isSafeInteger(pageValue) && pageValue >= 0 && pageValue <= 999 ? pageValue : 0,
    tab: tabValue === "actualites" ? "actualites" : "offres",
    selected: Number.isSafeInteger(selectedValue) && selectedValue > 0 ? selectedValue : undefined,
    saved: params.get("saved") === "1",
    category: ["ANNONCE", "CONSEIL", "EVENEMENT", "PLATEFORME"].includes(categoryValue ?? "") ? categoryValue! : undefined,
  };
}

export function serializeJobBoardState(state: JobBoardState) {
  const params = new URLSearchParams();
  if (state.q) params.set("q", state.q);
  state.skills.forEach((skill) => params.append("skills", skill));
  if (state.exp) params.set("exp", state.exp);
  if (state.sort !== (state.q ? "relevance" : "recent")) params.set("sort", state.sort);
  if (state.page > 0) params.set("page", String(state.page));
  if (state.tab !== "offres") params.set("tab", state.tab);
  if (state.selected) params.set("selected", String(state.selected));
  if (state.saved) params.set("saved", "1");
  if (state.category) params.set("category", state.category);
  return params;
}

export function canonicalizeJobBoardParams(params: URLSearchParams) {
  return serializeJobBoardState(parseJobBoardState(params));
}

export function experienceBounds(exp: JobBoardExperience | "") {
  if (exp === "0-1") return { minExperience: 0, maxExperience: 1 };
  if (exp === "2-4") return { minExperience: 2, maxExperience: 4 };
  if (exp === "5+") return { minExperience: 5 };
  return {};
}

export function highlightText(value: string, query: string): Array<{ text: string; match: boolean }> {
  const needle = query.trim();
  if (!needle) return [{ text: value, match: false }];
  const escaped = needle.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
  const parts = value.split(new RegExp(`(${escaped})`, "ig"));
  return parts.filter(Boolean).map((text) => ({ text, match: text.toLocaleLowerCase() === needle.toLocaleLowerCase() }));
}

export const SAVED_OFFERS_KEY = "recruithub:job-board:saved:v1";
export const RECENT_SEARCHES_KEY = "recruithub:job-board:recent:v1";

export function readSavedOfferIds(raw: string | null): number[] {
  try {
    const value: unknown = raw ? JSON.parse(raw) : [];
    if (!Array.isArray(value)) return [];
    return [...new Set(value.filter((item): item is number => Number.isSafeInteger(item) && item > 0))].slice(0, 100);
  } catch { return []; }
}

export function pruneSavedOfferIds(ids: number[], existingIds: Set<number>) {
  return ids.filter((id) => existingIds.has(id));
}

export function addRecentSearch(raw: string | null, query: string): string[] {
  const normalized = query.trim().slice(0, 100);
  if (!normalized) return readRecentSearches(raw);
  return [normalized, ...readRecentSearches(raw).filter((item) => item.toLocaleLowerCase() !== normalized.toLocaleLowerCase())].slice(0, 5);
}

export function readRecentSearches(raw: string | null): string[] {
  try {
    const value: unknown = raw ? JSON.parse(raw) : [];
    return Array.isArray(value) ? [...new Set(value.filter((item): item is string => typeof item === "string" && item.trim().length > 0).map((item) => item.trim().slice(0, 100)))].slice(0, 5) : [];
  } catch { return []; }
}

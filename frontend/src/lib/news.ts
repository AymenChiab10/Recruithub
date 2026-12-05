import type { NewsCategory } from "../api/types";

export const newsCategoryLabels: Record<NewsCategory, string> = {
  ANNONCE: "Annonce", CONSEIL: "Conseil", EVENEMENT: "Événement", PLATEFORME: "Plateforme",
};

export function estimateReadingMinutes(content: string) {
  return Math.max(1, Math.ceil(content.trim().split(/\s+/).filter(Boolean).length / 200));
}

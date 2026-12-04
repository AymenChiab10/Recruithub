import type { PublicOffer } from "../api/types";

export type ExperienceFilter = "all" | "junior" | "intermediate" | "senior";

export function filterPublicOffers(
  offers: PublicOffer[],
  skillFilter: string,
  experienceFilter: ExperienceFilter,
): PublicOffer[] {
  return offers.filter((offer) => {
    if (skillFilter && !offer.requiredSkills?.some((skill) =>
      skill.toLocaleLowerCase("fr").includes(skillFilter.toLocaleLowerCase("fr")))) return false;
    const years = offer.requiredExperienceYears;
    if (experienceFilter === "junior" && (years == null || years > 1)) return false;
    if (experienceFilter === "intermediate" && (years == null || years < 2 || years > 4)) return false;
    if (experienceFilter === "senior" && (years == null || years < 5)) return false;
    return true;
  });
}

export function topRequiredSkills(offers: PublicOffer[]) {
  const counts = new Map<string, number>();
  offers.forEach((offer) => offer.requiredSkills?.forEach((skill) => {
    const normalized = skill.trim();
    if (normalized) counts.set(normalized, (counts.get(normalized) ?? 0) + 1);
  }));
  return [...counts.entries()].sort((a, b) => b[1] - a[1] || a[0].localeCompare(b[0], "fr")).slice(0, 5);
}

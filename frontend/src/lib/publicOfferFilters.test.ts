import { describe, expect, it } from "vitest";
import type { PublicOffer } from "../api/types";
import { filterPublicOffers, topRequiredSkills } from "./publicOfferFilters";

const offers: PublicOffer[] = [
  { id: 1, title: "Junior Java", description: "", requiredSkills: ["Java", "Spring"], requiredExperienceYears: 1 },
  { id: 2, title: "Senior Java", description: "", requiredSkills: ["Java", "Kubernetes"], requiredExperienceYears: 6 },
  { id: 3, title: "Open role", description: "", requiredSkills: [], requiredExperienceYears: null },
];

describe("public offer filters", () => {
  it("filters by skill and experience without inventing offer fields", () => {
    expect(filterPublicOffers(offers, "java", "junior").map((offer) => offer.id)).toEqual([1]);
  });

  it("counts required skills from loaded offers", () => {
    expect(topRequiredSkills(offers)).toEqual([["Java", 2], ["Kubernetes", 1], ["Spring", 1]]);
  });
});

import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import { MemoryRouter } from "react-router-dom";
import { OfferCard } from "./LandingPage";

describe("OfferCard", () => {
  it("renders real offer details and sends the selected offer to the apply action", async () => {
    const user = userEvent.setup();
    const onApply = vi.fn();
    const offer = {
      id: 17,
      title: "Développeuse Java",
      description: "Créer des services RecruitHub.",
      requiredSkills: ["Java", "Spring"],
      requiredExperienceYears: 2,
    };
    render(
      <MemoryRouter>
        <OfferCard authAvailable canApply offer={offer} onApply={onApply} recruiter={false} />
      </MemoryRouter>,
    );

    expect(screen.getByRole("heading", { name: "Développeuse Java" })).toBeTruthy();
    expect(screen.getByText("Java")).toBeTruthy();
    await user.click(screen.getByRole("button", { name: /postuler/i }));
    expect(onApply).toHaveBeenCalledWith(offer);
  });
});

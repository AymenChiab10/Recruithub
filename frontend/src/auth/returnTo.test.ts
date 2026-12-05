import { describe, expect, it } from "vitest";
import { DEFAULT_RETURN_TO, safeReturnTo } from "./returnTo";

describe("safeReturnTo", () => {
  it("keeps an internal route including its query and hash", () => {
    expect(safeReturnTo("/offres/42?apply=1#details")).toBe("/offres/42?apply=1#details");
      expect(safeReturnTo("/emploi?q=Java&selected=42")).toBe("/emploi?q=Java&selected=42");
  });

  it.each(["https://example.invalid", "//example.invalid/path", "/\\example.invalid", "dashboard"]) (
    "rejects unsafe destination %s",
    (target) => expect(safeReturnTo(target)).toBe(DEFAULT_RETURN_TO),
  );
});

import { describe, expect, it } from "vitest";
import { DEFAULT_RETURN_TO, safeReturnTo } from "./returnTo";

describe("safeReturnTo", () => {
  it("keeps an internal route including its query and hash", () => {
    expect(safeReturnTo("/offres/42?apply=1#details")).toBe("/offres/42?apply=1#details");
  });

  it.each(["https://example.invalid", "//example.invalid/path", "/\\example.invalid", "dashboard"]) (
    "rejects unsafe destination %s",
    (target) => expect(safeReturnTo(target)).toBe(DEFAULT_RETURN_TO),
  );
});

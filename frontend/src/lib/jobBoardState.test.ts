import { describe, expect, it } from "vitest";
import { addRecentSearch, highlightText, parseJobBoardState, pruneSavedOfferIds, readSavedOfferIds } from "./jobBoardState";

describe("job board URL state and local preferences", () => {
  it("cleans invalid URL parameters and keeps supported filters", () => {
    const state = parseJobBoardState(new URLSearchParams("q=%3Cscript%3E&skills=Java&skills=Java&exp=unknown&sort=relevance&page=-3&tab=evil&selected=0"));
    expect(state.q).toBe("<script>");
    expect(state.skills).toEqual(["Java"]);
    expect(state.exp).toBe("");
    expect(state.sort).toBe("relevance");
    expect(state.page).toBe(0);
    expect(state.tab).toBe("offres");
    expect(state.selected).toBeUndefined();
  });

  it("highlights with text segments, not injected HTML", () => {
    expect(highlightText("<img> Java developer", "Java")).toEqual([
      { text: "<img> ", match: false }, { text: "Java", match: true }, { text: " developer", match: false },
    ]);
  });

  it("validates and prunes saved IDs, and retains only five recent searches", () => {
    const ids = readSavedOfferIds('[1,"2",-1,1,3]');
    expect(pruneSavedOfferIds(ids, new Set([1, 3]))).toEqual([1, 3]);
    expect(readSavedOfferIds("not-json")).toEqual([]);
    expect(addRecentSearch(null, " Java ")).toEqual(["Java"]);
    const recents = Array.from({ length: 7 }, (_, i) => `q${i}`).reduce((raw, query) => JSON.stringify(addRecentSearch(raw, query)), null as string | null);
    expect(JSON.parse(recents ?? "[]")).toHaveLength(5);
  });
});

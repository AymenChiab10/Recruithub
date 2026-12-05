import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { SafeMarkdown } from "./SafeMarkdown";
import { estimateReadingMinutes } from "../lib/news";

describe("SafeMarkdown", () => {
  it("renders Markdown while dropping raw HTML, remote images, and unsafe links", () => {
    const { container } = render(<SafeMarkdown content={'# Hello\n\n<script>alert(1)</script>\n\n[unsafe](javascript:alert(1))\n\n![remote](https://example.com/a.png)'} />);
    expect(screen.getByRole("heading", { name: "Hello" })).toBeTruthy();
    expect(container.querySelector("script")).toBeNull();
    expect(container.querySelector("img")).toBeNull();
    expect(container.querySelector('a[href^="javascript:"]')).toBeNull();
  });

  it("adds safe attributes to outbound links and estimates reading time", () => {
    const { container } = render(<SafeMarkdown content="[RecruitHub](https://example.org)" />);
    expect(container.querySelector("a")?.getAttribute("rel")).toBe("noopener noreferrer nofollow");
    expect(estimateReadingMinutes("un deux trois")).toBe(1);
    expect(estimateReadingMinutes(Array.from({ length: 201 }, () => "mot").join(" "))).toBe(2);
  });
});

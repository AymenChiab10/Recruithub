import { expect, type Page } from "@playwright/test";

export const candidateCredentials = {
  username: process.env.E2E_CANDIDATE_USER,
  password: process.env.E2E_CANDIDATE_PASSWORD,
};

export const recruiterCredentials = {
  username: process.env.E2E_RECRUITER_USER,
  password: process.env.E2E_RECRUITER_PASSWORD,
};

export function requiredCredential(value: string | undefined, name: string) {
  if (!value) {
    throw new Error(`${name} must be set in the test environment.`);
  }
  return value;
}

export async function login(
  page: Page,
  username: string,
  password: string,
  role: "candidate" | "recruiter",
) {
  await page.goto("/");
  await page.getByRole("button", { name: "Se connecter" }).first().click();
  await page.locator("#username").waitFor({ state: "visible", timeout: 30_000 });
  await page.locator("#username").fill(username);
  await page.locator("#password").fill(password);
  await page.locator("#kc-login").click();
  await expect(page.locator(".role-badge")).toContainText(role, { timeout: 30_000 });
}

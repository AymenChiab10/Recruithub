import { expect, test } from "@playwright/test";
import {
  candidateCredentials,
  login,
  recruiterCredentials,
  requiredCredential,
} from "./auth";

test("candidate cannot access ranking or system pages", async ({ page }) => {
  await login(
    page,
    requiredCredential(candidateCredentials.username, "E2E_CANDIDATE_USER"),
    requiredCredential(candidateCredentials.password, "E2E_CANDIDATE_PASSWORD"),
    "candidate",
  );

  await expect(page.getByRole("link", { name: "Mon espace" })).toBeVisible();
  await expect(page.getByRole("link", { name: "Classement" })).toHaveCount(0);
  await expect(page.getByRole("link", { name: "Système" })).toHaveCount(0);

  await page.goto("/ranking");
  await expect(page).toHaveURL(/\/ranking$/);
  await expect(page.getByRole("heading", { name: "Accès refusé · 403" })).toBeVisible();
  await page.goto("/system");
  await expect(page).toHaveURL(/\/system$/);
  await expect(page.getByRole("heading", { name: "Accès refusé · 403" })).toBeVisible();
});

test("recruiter can access ranking and system pages", async ({ page }) => {
  await login(
    page,
    requiredCredential(recruiterCredentials.username, "E2E_RECRUITER_USER"),
    requiredCredential(recruiterCredentials.password, "E2E_RECRUITER_PASSWORD"),
    "recruiter",
  );

  await expect(page.getByRole("link", { name: "Classement" })).toBeVisible();
  await expect(page.getByRole("link", { name: "Système" })).toBeVisible();

  await page.getByRole("link", { name: "Classement" }).click();
  await expect(
    page.getByRole("heading", { name: "Un classement lisible, sans bruit." }),
  ).toBeVisible({ timeout: 30_000 });
  await page.getByRole("link", { name: "Système" }).click();
  await expect(
    page.getByRole("heading", { name: "Tout commence par une connexion." }),
  ).toBeVisible({ timeout: 30_000 });
});

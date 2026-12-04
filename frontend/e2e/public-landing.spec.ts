import { expect, test } from "@playwright/test";
import { candidateCredentials, login, recruiterCredentials, requiredCredential } from "./auth";

test("anonymous can search a real offer and return to its detail after login", async ({ browser }) => {
  const recruiter = await browser.newPage();
  const visitor = await browser.newPage();
  const title = `Public E2E role ${Date.now()}`;
  try {
    await login(
      recruiter,
      requiredCredential(recruiterCredentials.username, "E2E_RECRUITER_USER"),
      requiredCredential(recruiterCredentials.password, "E2E_RECRUITER_PASSWORD"),
      "recruiter",
    );
    await recruiter.goto("/offers");
    await recruiter.getByRole("button", { name: "Nouvelle offre" }).click();
    await recruiter.locator("#offer-title").fill(title);
    await recruiter.locator("#offer-description").fill("Offre réelle créée pour le scénario public.");
    await recruiter.locator("#offer-skills").fill("Java");
    await recruiter.locator("#offer-skills").press("Enter");
    const created = recruiter.waitForResponse((response) =>
      response.url().endsWith("/api/v1/offers") && response.request().method() === "POST",
    );
    await recruiter.getByRole("button", { name: "Créer l’offre" }).click();
    const offer = await (await created).json() as { id: number };

    await visitor.goto("/");
    await expect(visitor.getByRole("heading", { name: /Le bon parcours/ })).toBeVisible();
    const search = visitor.getByRole("searchbox", { name: "Rechercher une offre" });
    await search.fill(title);
    await expect(visitor.getByRole("link", { name: title })).toBeVisible();
    await search.fill("");
    await visitor.getByRole("button", { name: "Java", exact: true }).click();
    await expect(visitor.getByRole("link", { name: title })).toBeVisible();
    await visitor.getByRole("link", { name: title }).click();
    await expect(visitor).toHaveURL(new RegExp(`/offres/${offer.id}$`));
    await visitor.getByRole("button", { name: "Se connecter pour postuler" }).click();
    await expect(visitor).toHaveURL(/\/realms\/recruithub\/protocol\/openid-connect\/auth/);
    await expect.poll(() => visitor.locator("body").evaluate((body) => getComputedStyle(body, "::before").content)).toContain("RecruitHub");
    await visitor.locator("#username").fill(requiredCredential(candidateCredentials.username, "E2E_CANDIDATE_USER"));
    await visitor.locator("#password").fill(requiredCredential(candidateCredentials.password, "E2E_CANDIDATE_PASSWORD"));
    await visitor.locator("#kc-login").click();
    await expect(visitor).toHaveURL(new RegExp(`/offres/${offer.id}\\?apply=1`), { timeout: 30_000 });
    await expect(visitor.getByRole("button", { name: "Postuler à cette offre" })).toBeVisible();
  } finally {
    await visitor.close();
    await recruiter.close();
  }
});

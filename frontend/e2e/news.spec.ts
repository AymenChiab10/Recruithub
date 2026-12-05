import { expect, test } from "@playwright/test";
import { candidateCredentials, login, recruiterCredentials, requiredCredential } from "./auth";

test("recruiter publishes an article that anonymous visitors can read", async ({ browser }) => {
  const recruiter = await browser.newPage();
  const visitor = await browser.newPage();
  const title = `Actualité E2E ${Date.now()}`;
  try {
    await login(recruiter, requiredCredential(recruiterCredentials.username, "E2E_RECRUITER_USER"), requiredCredential(recruiterCredentials.password, "E2E_RECRUITER_PASSWORD"), "recruiter");
    await recruiter.goto("/news");
    await recruiter.getByRole("button", { name: "Nouvel article" }).click();
    await recruiter.getByLabel("Titre").fill(title);
    await recruiter.getByLabel("Résumé").fill("Un article créé pour vérifier le parcours éditorial.");
    await recruiter.getByLabel("Contenu Markdown").fill("## Information\n\nTexte de démonstration pour le scénario Playwright.");
    const create = recruiter.waitForResponse((response) => response.url().endsWith("/api/v1/news") && response.request().method() === "POST");
    await recruiter.getByRole("button", { name: "Enregistrer le brouillon" }).click();
    const draft = await (await create).json() as { id: number };
    await expect(recruiter.getByRole("heading", { name: title })).toBeVisible();
    await expect(visitor).toHaveURL(/about:blank/);
    await visitor.goto(`/actualites/${draft.id}`);
    await expect(visitor.getByRole("heading", { name: "Cette actualité est introuvable" })).toBeVisible();
    await recruiter.getByRole("button", { name: "Publier" }).click();
    await expect(recruiter.getByText("Actualité publiée.")).toBeVisible();
    await visitor.reload();
    await expect(visitor.getByRole("heading", { name: title })).toBeVisible();
    await expect(visitor.getByRole("heading", { name: "Information" })).toBeVisible();
  } finally {
    await visitor.close();
    await recruiter.close();
  }
});

test("candidate cannot open the editorial management area", async ({ browser }) => {
  const candidate = await browser.newPage();
  try {
    await login(candidate, requiredCredential(candidateCredentials.username, "E2E_CANDIDATE_USER"), requiredCredential(candidateCredentials.password, "E2E_CANDIDATE_PASSWORD"), "candidate");
    await candidate.goto("/news");
    await expect(candidate.getByRole("heading", { name: /Accès refusé/ })).toBeVisible();
  } finally {
    await candidate.close();
  }
});

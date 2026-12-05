import { expect, test } from "@playwright/test";
import AxeBuilder from "@axe-core/playwright";
import { login, recruiterCredentials, requiredCredential } from "./auth";

test("public job board searches, filters, selects, and restores a real offer", async ({ browser }) => {
  const recruiter = await browser.newPage();
  const visitor = await browser.newPage();
  const title = `Job board E2E ${Date.now()}`;
  try {
    await login(recruiter, requiredCredential(recruiterCredentials.username, "E2E_RECRUITER_USER"), requiredCredential(recruiterCredentials.password, "E2E_RECRUITER_PASSWORD"), "recruiter");
    await recruiter.goto("/offers");
    await recruiter.getByRole("button", { name: "Nouvelle offre" }).click();
    await recruiter.locator("#offer-title").fill(title);
    await recruiter.locator("#offer-description").fill("Offre créée pour le scénario public du job board.");
    await recruiter.locator("#offer-skills").fill("JobBoardE2E");
    await recruiter.locator("#offer-skills").press("Enter");
    const created = recruiter.waitForResponse((response) => response.url().endsWith("/api/v1/offers") && response.request().method() === "POST");
    await recruiter.getByRole("button", { name: "Créer l’offre" }).click();
    const offer = await (await created).json() as { id: number };

    await visitor.goto("/emploi");
    const search = visitor.getByRole("textbox", { name: "Métier, compétence ou mot-clé" });
    await search.fill(title);
    await expect(visitor).toHaveURL(/q=Job\+board\+E2E/);
    await expect(visitor.getByRole("option").filter({ hasText: title })).toBeVisible();
    await visitor.reload();
    await expect(visitor.getByRole("option").filter({ hasText: title })).toBeVisible();
    await visitor.getByRole("option").filter({ hasText: title }).click();
    await expect(visitor.getByRole("heading", { name: title })).toBeVisible();
    await expect(visitor.getByRole("heading", { name: "Offres similaires" })).toBeVisible();

    await visitor.getByRole("button", { name: "Enregistrer" }).click();
    await visitor.reload();
    await visitor.getByRole("checkbox", { name: /Enregistrées/ }).check();
    await expect(visitor.getByRole("option").filter({ hasText: title })).toBeVisible();

    await visitor.getByRole("tab", { name: /Actualités/ }).click();
    await expect(visitor).toHaveURL(/tab=actualites/);
    await expect(visitor.getByRole("group", { name: "Filtrer les actualités par catégorie" })).toBeVisible();

    await visitor.getByRole("tab", { name: /Offres/ }).click();
    await visitor.setViewportSize({ width: 390, height: 844 });
    await visitor.getByRole("option").filter({ hasText: title }).click();
    await expect(visitor).toHaveURL(new RegExp(`/emploi/offres/${offer.id}`));
    await expect(visitor.getByRole("main", { name: "Détail de l’offre" })).toBeVisible();
    await visitor.getByRole("button", { name: "Retour aux offres" }).click();
    await expect(visitor).toHaveURL(/\/emploi\?/);
    await expect(visitor.getByRole("option").filter({ hasText: title })).toBeVisible();
  } finally {
    await visitor.close();
    await recruiter.close();
  }
});

test("job board has no serious or critical axe violations", async ({ page }) => {
  await page.goto("/emploi");
  await expect(page.getByRole("heading", { name: /Trouvez votre prochaine opportunité/ })).toBeVisible();
  const results = await new AxeBuilder({ page }).withTags(["wcag2a", "wcag2aa", "wcag21aa"]).analyze();
  expect(results.violations.filter((violation) => violation.impact === "serious" || violation.impact === "critical")).toEqual([]);
});

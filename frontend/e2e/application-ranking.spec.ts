import { expect, test, type Page } from "@playwright/test";
import {
  candidateCredentials,
  login,
  recruiterCredentials,
  requiredCredential,
} from "./auth";

async function ensureDemoProfile(page: Page) {
  await page.goto("/candidates");
  const createProfile = page.getByRole("button", { name: "Créer mon profil" });
  await expect
    .poll(async () =>
      (await page.locator("article.entity-card").count()) > 0 || await createProfile.isVisible(),
    )
    .toBeTruthy();
  if (await createProfile.isVisible()) {
    await createProfile.click();
    await page.getByRole("button", { name: "Remplir avec le candidat de démo" }).click();
    const createResponse = page.waitForResponse(
      (response) =>
        response.url().endsWith("/api/v1/candidates") &&
        response.request().method() === "POST",
    );
    await page.getByRole("button", { name: "Créer le candidat" }).click();
    await createResponse;
  }
}

test("candidate application reaches SCORED and appears in recruiter ranking", async ({ browser }) => {
  const recruiterPage = await browser.newPage();
  const candidatePage = await browser.newPage();
  const offerTitle = `E2E Java role ${Date.now()}`;
  let offerId: number | undefined;

  try {
    await login(
      recruiterPage,
      requiredCredential(recruiterCredentials.username, "E2E_RECRUITER_USER"),
      requiredCredential(recruiterCredentials.password, "E2E_RECRUITER_PASSWORD"),
      "recruiter",
    );
    await recruiterPage.goto("/offers");
    await recruiterPage.getByRole("button", { name: "Nouvelle offre" }).click();
    await recruiterPage.locator("#offer-title").fill(offerTitle);
    await recruiterPage.locator("#offer-description").fill("Offer created by the end-to-end test.");
    await recruiterPage.locator("#offer-skills").fill("Java");
    await recruiterPage.locator("#offer-skills").press("Enter");
    const offerResponse = recruiterPage.waitForResponse(
      (response) =>
        response.url().endsWith("/api/v1/offers") &&
        response.request().method() === "POST",
    );
    await recruiterPage.getByRole("button", { name: "Créer l’offre" }).click();
    const offer = (await (await offerResponse).json()) as { id: number };
    offerId = offer.id;

    await login(
      candidatePage,
      requiredCredential(candidateCredentials.username, "E2E_CANDIDATE_USER"),
      requiredCredential(candidateCredentials.password, "E2E_CANDIDATE_PASSWORD"),
      "candidate",
    );
    await ensureDemoProfile(candidatePage);
    await candidatePage.goto("/applications");
    await expect(candidatePage.locator("#application-candidate option").nth(1)).toBeAttached();
    await candidatePage.locator("#application-candidate").selectOption({ index: 1 });
    await candidatePage.locator("#application-offer").selectOption(String(offerId));
    const applicationResponse = candidatePage.waitForResponse(
      (response) =>
        response.url().endsWith("/api/v1/candidatures") &&
        response.request().method() === "POST",
    );
    await candidatePage.getByRole("button", { name: "Envoyer la candidature" }).click();
    const application = (await (await applicationResponse).json()) as { id: number; status: string };
    if (application.status !== "SCORED") {
      await expect(candidatePage.locator(".recent-created .status-badge")).toHaveText(
        "Scorée",
        { timeout: 180_000 },
      );
    }

    await recruiterPage.getByRole("link", { name: "Classement" }).click();
    await recruiterPage.locator("#ranking-offer").selectOption(String(offerId));
    await expect(
      recruiterPage.getByText("Demo Candidate", { exact: true }).first(),
    ).toBeVisible({ timeout: 30_000 });

    await recruiterPage.getByRole("button", {
      name: `Accepter la candidature #${application.id}`,
    }).click();
    await expect(recruiterPage.getByRole("alertdialog")).toBeVisible();
    await recruiterPage.getByLabel("Commentaire facultatif").fill("Votre expérience correspond à nos besoins.");
    await recruiterPage.getByRole("button", { name: "Confirmer l’acceptation" }).click();
    await expect(recruiterPage.getByText("Décision enregistrée")).toBeVisible();

    await candidatePage.goto("/applications");
    const decidedApplication = candidatePage.locator(".application-card")
      .filter({ hasText: `Candidature #${application.id}` });
    await expect(decidedApplication.getByText("Acceptée")).toBeVisible({ timeout: 30_000 });
    await expect(decidedApplication.getByText("Commentaire du recruteur :"))
      .toContainText("Votre expérience correspond à nos besoins.");
  } finally {
    await candidatePage.close();
    await recruiterPage.close();
  }
});

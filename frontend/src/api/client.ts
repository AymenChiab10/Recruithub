import { keycloak } from "../auth/keycloak";

const apiBaseUrl = (
  import.meta.env.VITE_API_BASE_URL ?? "http://localhost:8085"
).replace(/\/+$/, "");

export class ApiError extends Error {
  constructor(
    message: string,
    public readonly status: number,
    public readonly fieldErrors: Record<string, string> = {},
  ) {
    super(message);
    this.name = "ApiError";
  }
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === "object" && value !== null && !Array.isArray(value);
}

function readFieldErrors(payload: unknown): Record<string, string> {
  if (!isRecord(payload) || !isRecord(payload.fields)) return {};
  return Object.fromEntries(
    Object.entries(payload.fields).filter(
      (entry): entry is [string, string] => typeof entry[1] === "string",
    ),
  );
}

async function readPayload(response: Response): Promise<unknown> {
  const text = await response.text();
  if (!text) return undefined;
  try {
    return JSON.parse(text) as unknown;
  } catch {
    throw new ApiError("Le serveur a renvoyé une réponse illisible.", response.status);
  }
}

export async function request<T>(
  path: string,
  init?: RequestInit,
): Promise<T> {
  if (!keycloak.authenticated) {
    throw new ApiError("Une session RecruitHub est requise.", 401);
  }
  try {
    await keycloak.updateToken(30);
  } catch {
    throw new ApiError("La session a expiré. Reconnectez-vous, puis réessayez.", 401);
  }

  let response: Response;
  try {
    const isFormData = typeof FormData !== "undefined" && init?.body instanceof FormData;
    response = await fetch(`${apiBaseUrl}${path}`, {
      ...init,
      headers: {
        ...(init?.body && !isFormData ? { "Content-Type": "application/json" } : {}),
        Authorization: `Bearer ${keycloak.token}`,
        ...init?.headers,
      },
    });
  } catch (error) {
    if (error instanceof ApiError) throw error;
    throw new ApiError(
      "Connexion impossible. Vérifiez que l’API Gateway est démarrée, puis réessayez.",
      0,
    );
  }

  const payload = await readPayload(response);
  if (!response.ok) {
    const message =
      isRecord(payload) && typeof payload.error === "string"
        ? payload.error
        : "La requête n’a pas abouti.";
    throw new ApiError(message, response.status, readFieldErrors(payload));
  }
  return payload as T;
}

export async function publicRequest<T>(path: string): Promise<T> {
  let response: Response;
  try {
    response = await fetch(`${apiBaseUrl}${path}`, {
      headers: { Accept: "application/json" },
    });
  } catch {
    throw new ApiError(
      "Les offres ne sont pas disponibles pour le moment. VÃ©rifiez la connexion Ã  RecruitHub.",
      0,
    );
  }

  const payload = await readPayload(response);
  if (!response.ok) {
    const message = isRecord(payload) && typeof payload.error === "string"
      ? payload.error
      : "Les offres ne peuvent pas Ãªtre chargÃ©es.";
    throw new ApiError(message, response.status, readFieldErrors(payload));
  }
  return payload as T;
}

export function jsonBody(value: unknown): string {
  return JSON.stringify(value);
}

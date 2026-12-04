export const DEFAULT_RETURN_TO = "/dashboard";
const RETURN_TO_KEY = "recruithub-return-to";

export function safeReturnTo(candidate: string | null | undefined): string {
  if (!candidate || !candidate.startsWith("/") || candidate.startsWith("//") || candidate.includes("\\")) {
    return DEFAULT_RETURN_TO;
  }

  try {
    const target = new URL(candidate, window.location.origin);
    if (target.origin !== window.location.origin) return DEFAULT_RETURN_TO;
    return `${target.pathname}${target.search}${target.hash}`;
  } catch {
    return DEFAULT_RETURN_TO;
  }
}

export function rememberReturnTo(candidate: string | null | undefined): string {
  const target = safeReturnTo(candidate);
  window.sessionStorage.setItem(RETURN_TO_KEY, target);
  return target;
}

export function takeReturnTo(): string {
  const target = safeReturnTo(window.sessionStorage.getItem(RETURN_TO_KEY));
  window.sessionStorage.removeItem(RETURN_TO_KEY);
  return target;
}

import { useEffect, useMemo, useState, type ReactNode } from "react";
import { keycloak } from "./keycloak";
import { AuthContext, type AppRole, type AuthContextValue } from "./AuthContext";
let initialization: Promise<boolean> | undefined;

export function AuthProvider({ children }: { children: ReactNode }) {
  const [ready, setReady] = useState(false);
  const [failed, setFailed] = useState(false);

  useEffect(() => {
    initialization ??= keycloak.init({
      onLoad: "login-required",
      pkceMethod: "S256",
      checkLoginIframe: false,
    });
    void initialization.then(() => setReady(true)).catch(() => setFailed(true));
  }, []);

  const value = useMemo<AuthContextValue>(() => {
    const roles = keycloak.realmAccess?.roles ?? [];
    const role: AppRole | null = roles.includes("admin")
      ? "admin"
      : roles.includes("recruiter")
        ? "recruiter"
        : roles.includes("candidate")
          ? "candidate"
          : null;
    return {
      ready,
      name: keycloak.tokenParsed?.name ?? keycloak.tokenParsed?.preferred_username ?? "Compte",
      email: keycloak.tokenParsed?.email ?? "",
      role,
      logout: () => void keycloak.logout({ redirectUri: window.location.origin }),
    };
  }, [ready]);

  if (!ready) {
    return (
      <main className="auth-loading" role="status">
        <strong>{failed ? "Connexion à Keycloak impossible." : "Connexion sécurisée en cours…"}</strong>
        {failed && <button className="button button-primary" onClick={() => window.location.reload()}>Réessayer</button>}
      </main>
    );
  }

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

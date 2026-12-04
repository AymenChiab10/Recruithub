import { useEffect, useMemo, useState, type ReactNode } from "react";
import { keycloak } from "./keycloak";
import { AuthContext, type AppRole, type AuthContextValue } from "./AuthContext";
import { DEFAULT_RETURN_TO, rememberReturnTo } from "./returnTo";

let initialization: Promise<boolean> | undefined;
const registrationEnabled = import.meta.env.VITE_KEYCLOAK_REGISTRATION_ENABLED === "true";

export function AuthProvider({ children }: { children: ReactNode }) {
  const [ready, setReady] = useState(false);
  const [available, setAvailable] = useState(true);
  const [sessionExpired, setSessionExpired] = useState(false);
  const [, updateAuthState] = useState(0);

  useEffect(() => {
    keycloak.onAuthSuccess = () => {
      setSessionExpired(false);
      updateAuthState((value) => value + 1);
    };
    keycloak.onAuthRefreshSuccess = () => {
      setSessionExpired(false);
      updateAuthState((value) => value + 1);
    };
    keycloak.onAuthLogout = () => updateAuthState((value) => value + 1);
    keycloak.onAuthRefreshError = () => setSessionExpired(true);
    keycloak.onTokenExpired = () => {
      void keycloak.updateToken(30).catch(() => setSessionExpired(true));
    };

    initialization ??= keycloak.init({
      onLoad: "check-sso",
      silentCheckSsoRedirectUri: `${window.location.origin}/silent-check-sso.html`,
      silentCheckSsoFallback: false,
      pkceMethod: "S256",
      checkLoginIframe: false,
    });
    void initialization
      .then(() => setReady(true))
      .catch(() => {
        setAvailable(false);
        setReady(true);
      });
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

    const redirectUri = (returnTo?: string) =>
      `${window.location.origin}${rememberReturnTo(returnTo ?? DEFAULT_RETURN_TO)}`;

    return {
      ready,
      available,
      authenticated: Boolean(keycloak.authenticated),
      sessionExpired,
      name: keycloak.tokenParsed?.name ?? keycloak.tokenParsed?.preferred_username ?? "Compte",
      email: keycloak.tokenParsed?.email ?? "",
      role,
      registrationEnabled,
      login: (returnTo) => {
        if (!available) return;
        void keycloak.login({ redirectUri: redirectUri(returnTo) });
      },
      register: () => {
        if (!available || !registrationEnabled) return;
        void keycloak.register({ redirectUri: redirectUri(DEFAULT_RETURN_TO) });
      },
      logout: () => {
        window.sessionStorage.removeItem("recruithub-return-to");
        void keycloak.logout({ redirectUri: `${window.location.origin}/` });
      },
    };
  }, [available, ready, sessionExpired]);

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

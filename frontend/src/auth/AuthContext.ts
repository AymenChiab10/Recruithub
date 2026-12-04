import { createContext } from "react";

export type AppRole = "candidate" | "recruiter" | "admin";

export type AuthContextValue = {
  ready: boolean;
  available: boolean;
  authenticated: boolean;
  sessionExpired: boolean;
  name: string;
  email: string;
  role: AppRole | null;
  registrationEnabled: boolean;
  login: (returnTo?: string) => void;
  register: () => void;
  logout: () => void;
};

export const AuthContext = createContext<AuthContextValue | null>(null);

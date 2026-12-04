import { createContext } from "react";

export type AppRole = "candidate" | "recruiter" | "admin";

export type AuthContextValue = {
  ready: boolean;
  name: string;
  email: string;
  role: AppRole | null;
  logout: () => void;
};

export const AuthContext = createContext<AuthContextValue | null>(null);

import { lazy } from "react";
import { MotionConfig } from "framer-motion";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { BrowserRouter, Navigate, Route, Routes } from "react-router-dom";
import type { ReactNode } from "react";
import { AppLayout } from "./components/Layout";
import { ToastProvider } from "./components/ToastProvider";
import { AuthProvider } from "./auth/AuthProvider";
import { useAuth } from "./auth/useAuth";

const DashboardPage = lazy(() =>
  import("./pages/DashboardPage").then((module) => ({ default: module.DashboardPage })),
);
const CandidatesPage = lazy(() =>
  import("./pages/CandidatesPage").then((module) => ({ default: module.CandidatesPage })),
);
const OffersPage = lazy(() =>
  import("./pages/OffersPage").then((module) => ({ default: module.OffersPage })),
);
const ApplicationsPage = lazy(() =>
  import("./pages/ApplicationsPage").then((module) => ({ default: module.ApplicationsPage })),
);
const RankingPage = lazy(() =>
  import("./pages/RankingPage").then((module) => ({ default: module.RankingPage })),
);
const SystemPage = lazy(() =>
  import("./pages/SystemPage").then((module) => ({ default: module.SystemPage })),
);
const InterviewsPage = lazy(() =>
  import("./pages/InterviewsPage").then((module) => ({ default: module.InterviewsPage })),
);
const DocumentsPage = lazy(() =>
  import("./pages/DocumentsPage").then((module) => ({ default: module.DocumentsPage })),
);
const NotFoundPage = lazy(() =>
  import("./pages/NotFoundPage").then((module) => ({ default: module.NotFoundPage })),
);

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 10_000,
      refetchOnWindowFocus: true,
    },
  },
});

function RecruiterRoute({ children }: { children: ReactNode }) {
  const { role } = useAuth();
  return role === "recruiter" || role === "admin"
    ? children
    : <Navigate replace to="/" />;
}

export function App() {
  return (
    <MotionConfig reducedMotion="user">
      <QueryClientProvider client={queryClient}>
        <ToastProvider>
          <AuthProvider>
            <BrowserRouter>
              <Routes>
                <Route element={<AppLayout />}>
                  <Route element={<DashboardPage />} index />
                  <Route element={<CandidatesPage />} path="candidates" />
                  <Route element={<OffersPage />} path="offers" />
                  <Route element={<ApplicationsPage />} path="applications" />
                  <Route element={<RecruiterRoute><RankingPage /></RecruiterRoute>} path="ranking" />
                  <Route element={<InterviewsPage />} path="interviews" />
                  <Route element={<DocumentsPage />} path="documents" />
                  <Route element={<RecruiterRoute><SystemPage /></RecruiterRoute>} path="system" />
                  <Route element={<NotFoundPage />} path="*" />
                </Route>
              </Routes>
            </BrowserRouter>
          </AuthProvider>
        </ToastProvider>
      </QueryClientProvider>
    </MotionConfig>
  );
}

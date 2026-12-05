import { lazy, useEffect, type ReactNode } from "react";
import { MotionConfig } from "framer-motion";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { BrowserRouter, Link, Navigate, Route, Routes, useLocation } from "react-router-dom";
import { AppLayout } from "./components/Layout";
import { ToastProvider } from "./components/ToastProvider";
import { RouteErrorBoundary } from "./components/RouteErrorBoundary";
import { AuthProvider } from "./auth/AuthProvider";
import { useAuth } from "./auth/useAuth";
import { LandingPage } from "./pages/LandingPage";

const DashboardPage = lazy(() => import("./pages/DashboardPage").then((module) => ({ default: module.DashboardPage })));
const CandidatesPage = lazy(() => import("./pages/CandidatesPage").then((module) => ({ default: module.CandidatesPage })));
const OffersPage = lazy(() => import("./pages/OffersPage").then((module) => ({ default: module.OffersPage })));
const ApplicationsPage = lazy(() => import("./pages/ApplicationsPage").then((module) => ({ default: module.ApplicationsPage })));
const RankingPage = lazy(() => import("./pages/RankingPage").then((module) => ({ default: module.RankingPage })));
const SystemPage = lazy(() => import("./pages/SystemPage").then((module) => ({ default: module.SystemPage })));
const InterviewsPage = lazy(() => import("./pages/InterviewsPage").then((module) => ({ default: module.InterviewsPage })));
const DocumentsPage = lazy(() => import("./pages/DocumentsPage").then((module) => ({ default: module.DocumentsPage })));
const NotFoundPage = lazy(() => import("./pages/NotFoundPage").then((module) => ({ default: module.NotFoundPage })));
const PublicOfferPage = lazy(() => import("./pages/PublicOfferPage").then((module) => ({ default: module.PublicOfferPage })));
const NewsDetailPage = lazy(() => import("./pages/NewsDetailPage").then((module) => ({ default: module.NewsDetailPage })));
const NewsManagementPage = lazy(() => import("./pages/NewsManagementPage").then((module) => ({ default: module.NewsManagementPage })));
const JobBoardPage = lazy(() => import("./pages/JobBoardPage").then((module) => ({ default: module.JobBoardPage })));

const queryClient = new QueryClient({
  defaultOptions: { queries: { staleTime: 10_000, refetchOnWindowFocus: true } },
});

function AuthMessage({ title, detail, action }: { title: string; detail: string; action?: ReactNode }) {
  return (
    <main className="auth-message">
      <a className="brand" href="/" aria-label="RecruitHub, accueil">
        <span aria-hidden="true" className="brand-mark"><span /><span /><span /></span>
        <strong>Recruit<span>Hub</span></strong>
      </a>
      <div className="glass-card auth-message-card" role="status">
        <p className="eyebrow">ESPACE SÉCURISÉ</p>
        <h1>{title}</h1>
        <p>{detail}</p>
        {action}
      </div>
    </main>
  );
}

function RequireAuth({ children }: { children: ReactNode }) {
  const auth = useAuth();
  const location = useLocation();

  useEffect(() => {
    if (auth.ready && auth.available && !auth.authenticated && !auth.sessionExpired) {
      auth.login(`${location.pathname}${location.search}${location.hash}`);
    }
  }, [auth, location.hash, location.pathname, location.search]);

  if (!auth.ready) {
    return <AuthMessage title="Connexion sécurisée" detail="Vérification de votre session…" />;
  }
  if (auth.sessionExpired) {
    return (
      <AuthMessage
        title="Votre session a expiré"
        detail="Reconnectez-vous pour continuer. Votre espace de travail restera protégé."
        action={<button className="button button-primary" onClick={() => auth.login(`${location.pathname}${location.search}`)} type="button">Se reconnecter</button>}
      />
    );
  }
  if (!auth.available) {
    return (
      <AuthMessage
        title="Connexion indisponible"
        detail="Keycloak ne répond pas. Les pages publiques restent accessibles ; réessayez quand le service sera disponible."
        action={<button className="button button-primary" onClick={() => window.location.reload()} type="button">Réessayer</button>}
      />
    );
  }
  if (!auth.authenticated) {
    return <AuthMessage title="Redirection vers la connexion" detail="Vous allez être redirigé vers Keycloak…" />;
  }
  return children;
}

function RecruiterRoute({ children }: { children: ReactNode }) {
  const { role } = useAuth();
  return role === "recruiter" || role === "admin" ? children : <AuthMessage title="Accès refusé · 403" detail="Cette page est réservée aux recruteurs et aux administrateurs." action={<Link className="button button-primary" to="/dashboard">Retour à mon espace</Link>} />;
}

export function App() {
  return (
    <MotionConfig reducedMotion="user">
      <QueryClientProvider client={queryClient}>
        <ToastProvider>
          <BrowserRouter>
            <AuthProvider>
              <Routes>
                <Route element={<RouteErrorBoundary><LandingPage /></RouteErrorBoundary>} path="/" />
                <Route element={<RouteErrorBoundary><PublicOfferPage /></RouteErrorBoundary>} path="/offres/:id" />
                <Route element={<RouteErrorBoundary><NewsDetailPage /></RouteErrorBoundary>} path="/actualites/:id" />
                <Route element={<RouteErrorBoundary><JobBoardPage /></RouteErrorBoundary>} path="/emploi" />
                <Route element={<RouteErrorBoundary><JobBoardPage /></RouteErrorBoundary>} path="/emploi/offres/:id" />
                <Route element={<RequireAuth><RouteErrorBoundary><AppLayout /></RouteErrorBoundary></RequireAuth>}>
                  <Route element={<Navigate replace to="/dashboard" />} index />
                  <Route element={<DashboardPage />} path="dashboard" />
                  <Route element={<CandidatesPage />} path="candidates" />
                  <Route element={<OffersPage />} path="offers" />
                  <Route element={<ApplicationsPage />} path="applications" />
                  <Route element={<RecruiterRoute><RankingPage /></RecruiterRoute>} path="ranking" />
                  <Route element={<InterviewsPage />} path="interviews" />
                  <Route element={<DocumentsPage />} path="documents" />
                  <Route element={<RecruiterRoute><SystemPage /></RecruiterRoute>} path="system" />
                  <Route element={<RecruiterRoute><NewsManagementPage /></RecruiterRoute>} path="news" />
                  <Route element={<NotFoundPage />} path="*" />
                </Route>
              </Routes>
            </AuthProvider>
          </BrowserRouter>
        </ToastProvider>
      </QueryClientProvider>
    </MotionConfig>
  );
}

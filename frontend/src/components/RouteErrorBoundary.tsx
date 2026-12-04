import { Component, type ErrorInfo, type ReactNode } from "react";
import { Link } from "react-router-dom";

interface State { failed: boolean; }

export class RouteErrorBoundary extends Component<{ children: ReactNode }, State> {
  state: State = { failed: false };

  static getDerivedStateFromError(): State {
    return { failed: true };
  }

  componentDidCatch(error: Error, info: ErrorInfo) {
    console.error("Route rendering failed", error, info.componentStack);
  }

  render() {
    if (this.state.failed) {
      return <main className="auth-message"><section className="glass-card auth-message-card" role="alert"><p className="eyebrow">RECRUITHUB</p><h1>Cette page ne s’est pas chargée.</h1><p>Réessayez ou revenez à votre espace.</p><Link className="button button-primary" to="/dashboard">Revenir au tableau de bord</Link></section></main>;
    }
    return this.props.children;
  }
}

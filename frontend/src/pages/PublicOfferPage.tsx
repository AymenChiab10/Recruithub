import { useEffect } from "react";
import { Link, useNavigate, useParams, useSearchParams } from "react-router-dom";
import { ArrowLeft, ArrowRight, BriefcaseBusiness, Check, Clock3, ShieldCheck } from "lucide-react";
import { usePublicOffer } from "../api/queries";
import { useAuth } from "../auth/useAuth";
import { Skeleton } from "../components/Feedback";

function Meta({ property, content }: { property: string; content: string }) {
  useEffect(() => {
    const isName = property === "description";
    const selector = isName ? `meta[name="${property}"]` : `meta[property="${property}"]`;
    let element = document.querySelector<HTMLMetaElement>(selector);
    if (!element) {
      element = document.createElement("meta");
      if (isName) element.name = property;
      else element.setAttribute("property", property);
      document.head.appendChild(element);
    }
    element.content = content;
  }, [property, content]);
  return null;
}

export function PublicOfferPage() {
  const { id: rawId } = useParams();
  const id = rawId && /^\d+$/.test(rawId) ? Number(rawId) : undefined;
  const auth = useAuth();
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const offerQuery = usePublicOffer(id);
  const offer = offerQuery.data;

  useEffect(() => {
    document.title = offer ? `${offer.title} — RecruitHub` : "Offre — RecruitHub";
  }, [offer]);

  const apply = () => {
    if (!offer) return;
    if (auth.role === "recruiter" || auth.role === "admin") navigate("/offers");
    else if (auth.authenticated) navigate(`/applications?offerId=${offer.id}`);
    else if (auth.available) auth.login(`/offres/${offer.id}?apply=1`);
  };

  if (offerQuery.isLoading) {
    return <main className="public-site"><div className="public-detail-wrap"><Link className="back-link" to="/#offres"><ArrowLeft size={16} /> Toutes les offres</Link><Skeleton rows={3} /></div></main>;
  }
  if (offerQuery.isError || !offer) {
    return (
      <main className="public-site">
        <div className="public-detail-wrap"><Link className="back-link" to="/#offres"><ArrowLeft size={16} /> Toutes les offres</Link>
          <section className="glass-card public-detail-state" role={offerQuery.isError ? "alert" : "status"}>
            <span className="offer-card-icon"><BriefcaseBusiness /></span><h1>{offerQuery.isError ? "Cette offre n’est pas disponible." : "Offre introuvable."}</h1><p>Revenez à la liste des offres pour découvrir les autres opportunités.</p><Link className="button button-primary" to="/#offres">Voir les offres<ArrowRight size={15} /></Link>
          </section>
        </div>
      </main>
    );
  }

  const description = offer.description?.trim() || `Découvrez l’offre ${offer.title} sur RecruitHub.`;
  return (
    <main className="public-site">
      <Meta property="description" content={description.slice(0, 155)} />
      <Meta property="og:title" content={`${offer.title} — RecruitHub`} />
      <Meta property="og:description" content={description.slice(0, 200)} />
      <Meta property="og:url" content={`${window.location.origin}/offres/${offer.id}`} />
      <Meta property="twitter:title" content={`${offer.title} — RecruitHub`} />
      <div className="public-detail-wrap">
        <Link className="back-link" to="/#offres"><ArrowLeft size={16} /> Toutes les offres</Link>
        <article className="public-detail-card">
          <div className="public-detail-cover"><span className="cover-orbit cover-orbit-a" /><span className="cover-orbit cover-orbit-b" /><span className="offer-card-icon"><BriefcaseBusiness size={21} /></span><span className="offer-label">OFFRE RECRITHUB · #{offer.id}</span></div>
          <div className="public-detail-content">
            <p className="eyebrow">OPPORTUNITÉ OUVERTE</p>
            <h1>{offer.title}</h1>
            <div className="detail-meta-row"><span><Clock3 size={15} />{offer.requiredExperienceYears == null ? "Expérience non précisée" : `${offer.requiredExperienceYears} an${offer.requiredExperienceYears === 1 ? "" : "s"} d’expérience requise`}</span><span><ShieldCheck size={15} />Parcours sécurisé</span></div>
            <section className="detail-description"><h2>À propos du poste</h2><p>{offer.description || "La description de cette offre sera précisée prochainement."}</p></section>
            <section className="detail-description"><h2>Compétences recherchées</h2>{offer.requiredSkills?.length ? <div className="public-tags detail-tags">{offer.requiredSkills.map((skill) => <span className="public-tag" key={skill}>{skill}</span>)}</div> : <p>Les compétences ne sont pas précisées pour cette offre.</p>}</section>
            <div className="detail-apply-row"><button className="button button-primary button-large" disabled={!auth.available && !auth.authenticated} onClick={apply} type="button">{auth.role === "recruiter" || auth.role === "admin" ? "Voir dans la gestion" : auth.authenticated ? "Postuler à cette offre" : "Se connecter pour postuler"}<ArrowRight size={16} /></button><span><Check size={14} />Aucune donnée personnelle n’est partagée sur cette page.</span></div>
            {searchParams.get("apply") === "1" && !auth.authenticated && <p className="apply-return-note">Connectez-vous pour continuer : vous pourrez envoyer votre candidature depuis votre espace sécurisé.</p>}
            {!auth.available && !auth.authenticated && <p className="apply-return-note" role="status">Keycloak est indisponible. Vous pouvez revenir plus tard pour postuler.</p>}
          </div>
        </article>
      </div>
    </main>
  );
}

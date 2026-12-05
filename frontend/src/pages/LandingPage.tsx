import { useEffect, useMemo, useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { AnimatePresence, motion } from "framer-motion";
import { ArrowDown, ArrowRight, ArrowUpRight, BriefcaseBusiness, Check, ChevronDown, Code2, Menu, Search, ShieldCheck, Sparkles, Users, X } from "lucide-react";
import { usePublicOffers } from "../api/queries";
import type { PublicOffer, PublicOfferSort } from "../api/types";
import { ThemeSwitch } from "../components/Layout";
import { EmptyState, Skeleton } from "../components/Feedback";
import { Button, Input, Select } from "../components/ui";
import { useAuth } from "../auth/useAuth";
import { filterPublicOffers, topRequiredSkills } from "../lib/publicOfferFilters";
import { NewsSection } from "../components/NewsSection";

const pipeline = [
  { name: "REST", color: "#6faeff", detail: "Candidature" },
  { name: "SOAP", color: "#ffb36b", detail: "Diplôme" },
  { name: "gRPC", color: "#64e5bc", detail: "Score" },
  { name: "Décision", color: "#c6c9d3", detail: "Suite donnée" },
];

function Brand() {
  return (
    <Link aria-label="RecruitHub, accueil" className="public-brand" to="/">
      <span aria-hidden="true" className="brand-mark"><span /><span /><span /></span>
      <span>Recruit<span>Hub</span></span>
    </Link>
  );
}

function PipelineIllustration() {
  return (
    <svg aria-label="Illustration des étapes du parcours, REST, SOAP, gRPC et décision" className="pipeline-illustration" role="img" viewBox="0 0 600 250">
      <defs>
        <linearGradient id="pipeline-line" x1="0" x2="1"><stop stopColor="#6faeff" /><stop offset=".54" stopColor="#ffb36b" /><stop offset="1" stopColor="#64e5bc" /></linearGradient>
        <filter id="pipeline-glow"><feGaussianBlur result="blur" stdDeviation="6" /><feMerge><feMergeNode in="blur" /><feMergeNode in="SourceGraphic" /></feMerge></filter>
      </defs>
      <path d="M70 122 C150 122 155 72 230 72 S320 174 385 174 S455 122 530 122" fill="none" opacity=".18" stroke="url(#pipeline-line)" strokeWidth="3" />
      <path d="M70 122 C150 122 155 72 230 72 S320 174 385 174 S455 122 530 122" fill="none" stroke="url(#pipeline-line)" strokeDasharray="7 12" strokeWidth="2" />
      {pipeline.map((step, index) => {
        const points = [{ x: 70, y: 122 }, { x: 230, y: 72 }, { x: 385, y: 174 }, { x: 530, y: 122 }];
        const point = points[index];
        return (
          <g key={step.name} filter="url(#pipeline-glow)">
            <circle cx={point.x} cy={point.y} fill="#0c1422" r="28" stroke={step.color} strokeOpacity=".7" strokeWidth="1.5" />
            <circle cx={point.x} cy={point.y} fill={step.color} fillOpacity=".12" r="20" />
            {index === 3 ? <path d={`M${point.x - 6} ${point.y} l4 4 9 -10`} fill="none" stroke={step.color} strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" /> : <circle cx={point.x} cy={point.y} fill={step.color} r="5" />}
            <text fill="#eff4ff" fontFamily="DM Sans, sans-serif" fontSize="12" fontWeight="700" textAnchor="middle" x={point.x} y={point.y + 49}>{step.name}</text>
            <text fill="#aab8cd" fontFamily="DM Sans, sans-serif" fontSize="10" textAnchor="middle" x={point.x} y={point.y + 66}>{step.detail}</text>
          </g>
        );
      })}
    </svg>
  );
}

export function OfferCard({ offer, onApply, canApply, authAvailable, recruiter }: {
  offer: PublicOffer;
  onApply: (offer: PublicOffer) => void;
  canApply: boolean;
  authAvailable: boolean;
  recruiter: boolean;
}) {
  return (
    <motion.article className="public-offer-card" layout initial={{ opacity: 0, y: 14 }} animate={{ opacity: 1, y: 0 }} exit={{ opacity: 0, y: -8 }}>
      <div className="public-offer-top"><span className="offer-card-icon"><BriefcaseBusiness size={17} /></span><span className="offer-label">OFFRE #{offer.id}</span></div>
      <Link className="public-offer-title" to={`/offres/${offer.id}`}><h3>{offer.title}</h3><ArrowUpRight aria-hidden="true" size={17} /></Link>
      <p className="public-offer-description">{offer.description || "Découvrez le rôle et les compétences recherchées."}</p>
      <div className="public-tags">
        {(offer.requiredSkills ?? []).slice(0, 4).map((skill) => <span className="public-tag" key={skill}>{skill}</span>)}
        {!offer.requiredSkills?.length && <span className="public-tag public-tag-muted">Compétences à préciser</span>}
      </div>
      <div className="public-offer-footer">
        <span>{offer.requiredExperienceYears == null ? "Expérience non précisée" : `${offer.requiredExperienceYears} an${offer.requiredExperienceYears === 1 ? "" : "s"} d’expérience`}</span>
        <button className="text-action" disabled={!authAvailable} onClick={() => onApply(offer)} type="button">
          {recruiter ? "Voir dans la gestion" : canApply ? "Postuler" : "Se connecter pour postuler"}<ArrowRight size={15} />
        </button>
      </div>
    </motion.article>
  );
}

export function LandingPage() {
  const auth = useAuth();
  const navigate = useNavigate();
  const [search, setSearch] = useState("");
  const [query, setQuery] = useState("");
  const [skillFilter, setSkillFilter] = useState("");
  const [experienceFilter, setExperienceFilter] = useState("all");
  const [sort, setSort] = useState<PublicOfferSort>("TITLE_ASC");
  const [menuOpen, setMenuOpen] = useState(false);
  const [scrolled, setScrolled] = useState(false);
  const offersQuery = usePublicOffers(query, sort);
  const offers = useMemo(() => offersQuery.data?.pages.flatMap((page) => page.content) ?? [], [offersQuery.data]);
  const total = offersQuery.data?.pages[0]?.totalElements;
  const skills = useMemo(() => topRequiredSkills(offers), [offers]);

  useEffect(() => {
    const timer = window.setTimeout(() => setQuery(search.trim()), 300);
    return () => window.clearTimeout(timer);
  }, [search]);

  useEffect(() => {
    const onScroll = () => setScrolled(window.scrollY > 18);
    onScroll();
    window.addEventListener("scroll", onScroll, { passive: true });
    return () => window.removeEventListener("scroll", onScroll);
  }, []);

  useEffect(() => {
    document.title = "RecruitHub — Les bonnes rencontres professionnelles";
    const description = document.querySelector('meta[name="description"]');
    description?.setAttribute("content", "Découvrez les offres RecruitHub et suivez un parcours de recrutement clair, de la candidature à la décision.");
  }, []);

  const visibleOffers = filterPublicOffers(offers, skillFilter, experienceFilter as "all" | "junior" | "intermediate" | "senior");

  const applyToOffer = (offer: PublicOffer) => {
    if (auth.role === "recruiter" || auth.role === "admin") {
      navigate("/offers");
    } else if (auth.authenticated) {
      navigate(`/applications?offerId=${offer.id}`);
    } else if (auth.available) {
      auth.login(`/offres/${offer.id}?apply=1`);
    }
  };

  return (
    <div className="public-site">
      <a className="skip-link" href="#main-content">Aller au contenu</a>
      <header className={`public-header ${scrolled ? "public-header-scrolled" : ""}`}>
        <div className="public-nav-wrap">
          <Brand />
          <button aria-expanded={menuOpen} aria-label={menuOpen ? "Fermer le menu" : "Ouvrir le menu"} className="public-menu-toggle" onClick={() => setMenuOpen(!menuOpen)} type="button">{menuOpen ? <X /> : <Menu />}</button>
          <nav aria-label="Navigation principale" className={`public-nav ${menuOpen ? "public-nav-open" : ""}`}>
            <a href="#offres" onClick={() => setMenuOpen(false)}>Offres</a>
            <a href="#actualites" onClick={() => setMenuOpen(false)}>Actualités</a>
            <a href="#fonctionnement" onClick={() => setMenuOpen(false)}>Fonctionnement</a>
            <a href="#publics" onClick={() => setMenuOpen(false)}>Pour qui</a>
            <a href="#faq" onClick={() => setMenuOpen(false)}>FAQ</a>
            <ThemeSwitch />
            {auth.authenticated ? <Link className="button button-primary nav-cta" to="/dashboard">Mon espace<ArrowRight size={15} /></Link> : (
              <>
                <button className="button button-quiet nav-login" disabled={!auth.available} onClick={() => auth.login("/dashboard")} type="button">Se connecter</button>
                {auth.registrationEnabled && <button className="button button-primary nav-cta" disabled={!auth.available} onClick={auth.register} type="button">Créer un compte</button>}
              </>
            )}
          </nav>
        </div>
      </header>

      <main id="main-content">
        <section className="landing-hero" aria-labelledby="hero-title">
          <div className="landing-grid" aria-hidden="true" />
          <div className="landing-hero-copy">
            <motion.p className="eyebrow landing-eyebrow" initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }}>RECRUTEMENT · PLUS LISIBLE, PLUS HUMAIN</motion.p>
            <motion.h1 id="hero-title" initial={{ opacity: 0, y: 14 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: .06 }}>Le bon parcours.<br /><span>La bonne rencontre.</span></motion.h1>
            <motion.p className="landing-subtitle" initial={{ opacity: 0, y: 12 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: .12 }}>Explorez des opportunités, suivez chaque étape et avancez avec une vision claire du recrutement.</motion.p>
            <motion.div className="landing-hero-actions" initial={{ opacity: 0, y: 10 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: .18 }}>
              <a className="button button-primary button-large" href="#offres">Voir les offres<ArrowDown size={16} /></a>
              {auth.authenticated ? <Link className="button button-glass button-large" to="/dashboard">Mon espace<ArrowRight size={16} /></Link> : <Button className="button-large" disabled={!auth.available} onClick={() => auth.login("/dashboard")} variant="glass">Se connecter<ArrowRight size={16} /></Button>}
            </motion.div>
            {!auth.available && <p className="auth-unavailable-note" role="status">La connexion est momentanément indisponible. Vous pouvez consulter les offres.</p>}
          </div>
          <motion.div className="landing-hero-art" initial={{ opacity: 0, scale: .96 }} animate={{ opacity: 1, scale: 1 }} transition={{ delay: .16, duration: .6 }}>
            <div className="art-orbit art-orbit-one" /><div className="art-orbit art-orbit-two" />
            <div className="art-card"><div className="art-card-top"><span className="art-status-dot" /> PARCOURS CANDIDATURE <Sparkles size={14} /></div><PipelineIllustration /><div className="art-card-bottom"><span><i className="legend-dot rest-dot" /> REST</span><span><i className="legend-dot soap-dot" /> SOAP</span><span><i className="legend-dot grpc-dot" /> gRPC</span><span><Check size={12} /> Décision</span></div></div>
            <span className="art-float art-float-top"><ShieldCheck size={15} /> Parcours sécurisé</span>
            <span className="art-float art-float-bottom"><Code2 size={15} /> Une étape après l’autre</span>
          </motion.div>
          <a aria-label="Découvrir les offres" className="hero-scroll" href="#offres"><span /> DÉCOUVRIR<ArrowDown size={13} /></a>
        </section>

        {!offersQuery.isError && total !== undefined && (
          <section aria-label="Données des offres" className="landing-stats section-wrap">
            <div className="landing-stat"><span className="stat-kicker">OFFRES PUBLIÉES</span><strong><motion.span key={total} initial={{ opacity: .4, y: 6 }} animate={{ opacity: 1, y: 0 }}>{total}</motion.span></strong><span>issues des offres RecruitHub</span></div>
            <div className="stat-divider" />
            <div className="landing-skills"><span className="stat-kicker">COMPÉTENCES RECHERCHÉES</span><div>{skills.length ? skills.slice(0, 3).map(([skill, count]) => <span className="skill-stat" key={skill}>{skill}<b>{count}</b></span>) : <span className="skill-stat-empty">Les compétences apparaîtront avec les offres.</span>}</div></div>
          </section>
        )}

        <section className="landing-section offers-section" id="offres" aria-labelledby="offers-title">
          <div className="section-wrap">
            <div className="section-heading-row">
              <div><p className="eyebrow">OPPORTUNITÉS DU MOMENT</p><h2 id="offers-title">Un rôle qui vous ressemble.</h2><p>Parcourez les offres disponibles et trouvez votre prochain terrain de jeu.</p></div>
              {total !== undefined && <span className="offers-total"><b>{total}</b> offre{total === 1 ? "" : "s"}</span>}
            </div>
            <div className="public-offer-filters">
              <label className="public-search"><Search aria-hidden="true" size={17} /><span className="sr-only">Rechercher une offre</span><Input onChange={(event) => setSearch(event.target.value)} placeholder="Titre ou compétence…" type="search" value={search} /></label>
              <label className="filter-control"><span className="sr-only">Trier les offres</span><Select onChange={(event) => setSort(event.target.value as PublicOfferSort)} value={sort}><option value="TITLE_ASC">Titre A à Z</option><option value="TITLE_DESC">Titre Z à A</option><option value="EXPERIENCE_ASC">Expérience croissante</option><option value="EXPERIENCE_DESC">Expérience décroissante</option></Select><ChevronDown aria-hidden="true" size={15} /></label>
              <label className="filter-control"><span className="sr-only">Filtrer par expérience</span><Select onChange={(event) => setExperienceFilter(event.target.value)} value={experienceFilter}><option value="all">Toute expérience</option><option value="junior">0–1 an</option><option value="intermediate">2–4 ans</option><option value="senior">5 ans et plus</option></Select><ChevronDown aria-hidden="true" size={15} /></label>
            </div>
            {skills.length > 0 && <div aria-label="Filtrer par compétence" className="skill-filter-row"><button aria-pressed={!skillFilter} className={`filter-chip ${!skillFilter ? "selected" : ""}`} onClick={() => setSkillFilter("")} type="button">Toutes</button>{skills.map(([skill]) => <button aria-pressed={skillFilter === skill} className={`filter-chip ${skillFilter === skill ? "selected" : ""}`} key={skill} onClick={() => setSkillFilter(skillFilter === skill ? "" : skill)} type="button">{skill}</button>)}</div>}
            {offersQuery.isLoading ? <Skeleton rows={4} /> : offersQuery.isError ? (
              <div className="public-error" role="alert"><strong>Les offres n’ont pas pu être chargées.</strong><p>Vérifiez que l’API RecruitHub est disponible.</p><button className="button button-primary" onClick={() => void offersQuery.refetch()} type="button">Réessayer</button></div>
            ) : visibleOffers.length === 0 ? (
              <EmptyState title="Aucune offre ne correspond" description="Essayez d’autres mots-clés ou retirez un filtre pour élargir la recherche." action={<button className="button button-quiet" onClick={() => { setSearch(""); setSkillFilter(""); setExperienceFilter("all"); }} type="button">Effacer les filtres</button>} />
            ) : (
              <>
                <motion.div className="public-offer-grid" layout>
                  <AnimatePresence mode="popLayout">{visibleOffers.map((offer) => <OfferCard authAvailable={auth.available} canApply={auth.role === "candidate"} key={offer.id} offer={offer} onApply={applyToOffer} recruiter={auth.role === "recruiter" || auth.role === "admin"} />)}</AnimatePresence>
                </motion.div>
                {offersQuery.hasNextPage && <div className="load-more-row"><button className="button button-glass" disabled={offersQuery.isFetchingNextPage} onClick={() => void offersQuery.fetchNextPage()} type="button">{offersQuery.isFetchingNextPage ? "Chargement…" : "Charger plus d’offres"}<ArrowDown size={15} /></button></div>}
              </>
            )}
          </div>
        </section>

        <NewsSection />

        <section className="landing-section how-section" id="fonctionnement" aria-labelledby="how-title">
          <div className="section-wrap"><div className="section-heading-row"><div><p className="eyebrow">COMMENT ÇA MARCHE</p><h2 id="how-title">Un parcours simple à suivre.</h2><p>Chaque étape a son rôle. Vous savez où vous en êtes.</p></div><span className="decorative-number">04</span></div>
            <div className="steps-grid">{[
              ["01", "Créez votre profil", "Présentez votre expérience et vos compétences."],
              ["02", "Postulez", "Choisissez une offre et envoyez votre candidature."],
              ["03", "Suivez l’évaluation", "Diplôme et score sont traités par les services RecruitHub."],
              ["04", "Recevez la décision", "Consultez la suite donnée et les informations d’entretien."],
            ].map(([number, title, text], index) => <motion.article className="step-card" initial={{ opacity: 0, y: 15 }} key={number} whileInView={{ opacity: 1, y: 0 }} viewport={{ once: true, amount: .3 }} transition={{ delay: index * .08 }}><span>{number}</span><h3>{title}</h3><p>{text}</p><i className={`step-line step-line-${index}`} /></motion.article>)}</div>
          </div>
        </section>

        <section className="landing-section audiences-section" id="publics" aria-labelledby="audiences-title"><div className="section-wrap"><p className="eyebrow">POUR CHAQUE ÉTAPE DE VOTRE RECRUTEMENT</p><h2 id="audiences-title">Candidat ou recruteur,<br />vous gardez le fil.</h2><div className="audiences-grid"><article className="audience-card candidate-audience"><span className="audience-icon"><Users size={19} /></span><p className="eyebrow">CÔTÉ CANDIDAT</p><h3>Votre parcours, au clair.</h3><ul><li><Check /> Suivi de candidature et de décision</li><li><Check /> Documents et entretiens au même endroit</li><li><Check /> Notifications par e-mail selon les étapes</li></ul></article><article className="audience-card recruiter-audience"><span className="audience-icon"><BriefcaseBusiness size={19} /></span><p className="eyebrow">CÔTÉ RECRUTEUR</p><h3>Vos décisions, mieux informées.</h3><ul><li><Check /> Classement par score confirmé</li><li><Check /> Vérification des diplômes</li><li><Check /> Décisions et planification d’entretiens</li></ul></article></div></div></section>

        <section className="trust-strip"><div className="section-wrap"><ShieldCheck size={21} /><div><strong>Un espace pensé pour des échanges sécurisés.</strong><span>Authentification Keycloak, rôles dédiés et accès vérifiés par les services.</span></div><span className="trust-mark">OIDC · PKCE</span></div></section>

        <section className="landing-section faq-section" id="faq" aria-labelledby="faq-title"><div className="section-wrap faq-wrap"><div><p className="eyebrow">QUESTIONS FRÉQUENTES</p><h2 id="faq-title">Vous voulez en savoir plus ?</h2><p>Quelques repères pour démarrer.</p></div><div className="faq-list"><details><summary>Les offres affichées sont-elles réelles ?<ChevronDown /></summary><p>Oui. Cette page charge les offres publiées dans RecruitHub. Si le service est indisponible, aucune offre fictive n’est affichée.</p></details><details><summary>Comment suivre une candidature ?<ChevronDown /></summary><p>Après connexion, votre espace présente l’avancement, la décision et les informations liées à vos démarches.</p></details><details><summary>Mes données sont-elles visibles par les autres candidats ?<ChevronDown /></summary><p>Non. Les accès aux profils et candidatures sont vérifiés côté serveur selon votre rôle et votre identité.</p></details></div></div></section>

        <section className="landing-final"><div className="section-wrap final-card"><span className="final-spark"><Sparkles size={20} /></span><p className="eyebrow">VOTRE PROCHAINE ÉTAPE COMMENCE ICI</p><h2>Faites avancer votre parcours.</h2><p>Explorez les opportunités ouvertes sur RecruitHub.</p><a className="button button-primary button-large" href="#offres">Explorer les offres<ArrowRight size={16} /></a></div></section>
      </main>
      <footer className="public-footer"><div className="section-wrap"><Brand /><span>RecruitHub · projet académique</span><a href="#main-content">Retour en haut ↑</a></div></footer>
    </div>
  );
}

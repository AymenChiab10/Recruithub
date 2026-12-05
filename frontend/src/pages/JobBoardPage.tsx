import { useCallback, useEffect, useMemo, useRef, useState, type KeyboardEvent, type Ref } from "react";
import { keepPreviousData, useQuery } from "@tanstack/react-query";
import { motion } from "framer-motion";
import { ArrowLeft, ArrowRight, Bookmark, BriefcaseBusiness, Check, ChevronDown, Clock3, Copy, ExternalLink, Heart, Search, SlidersHorizontal, X } from "lucide-react";
import { Link, useNavigate, useParams, useSearchParams } from "react-router-dom";
import { api } from "../api/api";
import { routes } from "../api/routes";
import { queryKeys, useApplications, useCandidates, usePublicNews, usePublicOffer, usePublicOfferFacets, useSimilarOffers } from "../api/queries";
import type { JobBoardExperience, NewsCategory, PublicOffer, PublicOfferSort } from "../api/types";
import { useAuth } from "../auth/useAuth";
import { NewsCard } from "../components/NewsSection";
import { EmptyState, Skeleton } from "../components/Feedback";
import { useToast } from "../hooks/useToast";
import { addRecentSearch, canonicalizeJobBoardParams, experienceBounds, highlightText, parseJobBoardState, pruneSavedOfferIds, readRecentSearches, readSavedOfferIds, RECENT_SEARCHES_KEY, SAVED_OFFERS_KEY, serializeJobBoardState } from "../lib/jobBoardState";
import { newsCategoryLabels } from "../lib/news";

const experienceOptions: Array<{ value: JobBoardExperience | ""; label: string }> = [
  { value: "", label: "Toute expérience" }, { value: "0-1", label: "0 à 1 an" },
  { value: "2-4", label: "2 à 4 ans" }, { value: "5+", label: "5 ans et plus" },
];
const newsCategories: Array<NewsCategory | "ALL"> = ["ALL", "ANNONCE", "CONSEIL", "EVENEMENT", "PLATEFORME"];

function Highlight({ text, query }: { text: string; query: string }) {
  return <>{highlightText(text, query).map((part, index) => part.match ? <mark key={index}>{part.text}</mark> : <span key={index}>{part.text}</span>)}</>;
}

export function JobBoardPage() {
  const routeOfferId = useParams().id;
  const mobileOfferId = routeOfferId && /^\d+$/.test(routeOfferId) ? Number(routeOfferId) : undefined;
  const [searchParams, setSearchParams] = useSearchParams();
  const state = useMemo(() => parseJobBoardState(searchParams), [searchParams]);
  const [searchDraft, setSearchDraft] = useState(state.q);
  const [savedIds, setSavedIds] = useState(() => readSavedOfferIds(localStorage.getItem(SAVED_OFFERS_KEY)));
  const [recentSearches, setRecentSearches] = useState(() => readRecentSearches(localStorage.getItem(RECENT_SEARCHES_KEY)));
  const [filtersOpen, setFiltersOpen] = useState(false);
  const navigate = useNavigate();
  const auth = useAuth();
  const toast = useToast();
  const isCandidate = auth.role === "candidate";
  const candidates = useCandidates(isCandidate);
  const applications = useApplications(isCandidate);
  const facets = usePublicOfferFacets();
  const bounds = experienceBounds(state.exp);
  const offersQuery = useQuery({
    queryKey: ["job-board-offers", state.q, state.skills, state.exp, state.sort, state.page],
    queryFn: () => api.publicOffers({ page: state.page, size: 20, q: state.q || undefined, skills: state.skills, ...bounds, sort: state.sort }),
    placeholderData: keepPreviousData,
  });
  const offers = useMemo(() => offersQuery.data?.content ?? [], [offersQuery.data?.content]);
  const savedOffersQuery = useQuery({
    queryKey: ["job-board-saved-offers", savedIds],
    queryFn: async () => Promise.all(savedIds.map((id) => api.publicOffer(id))),
    enabled: state.saved && savedIds.length > 0,
    staleTime: 60_000,
  });
  const filteredSaved = useMemo(() => {
    const q = state.q.toLocaleLowerCase("fr");
    return (savedOffersQuery.data ?? []).filter((offer) =>
      (!q || `${offer.title} ${offer.description ?? ""} ${(offer.requiredSkills ?? []).join(" ")}`.toLocaleLowerCase("fr").includes(q)) &&
      state.skills.every((skill) => offer.requiredSkills?.some((required) => required.toLocaleLowerCase() === skill.toLocaleLowerCase())) &&
      (bounds.minExperience === undefined || (offer.requiredExperienceYears ?? -1) >= bounds.minExperience) &&
      (bounds.maxExperience === undefined || (offer.requiredExperienceYears ?? -1) <= bounds.maxExperience));
  }, [bounds.maxExperience, bounds.minExperience, savedOffersQuery.data, state.q, state.skills]);
  const savedPages = Math.ceil(filteredSaved.length / 20);
  const listOffers = useMemo(() => {
    if (!state.saved) return offers;
    const sorted = [...filteredSaved].sort((left, right) => state.sort === "title" ? left.title.localeCompare(right.title, "fr") : right.id - left.id);
    return sorted.slice(state.page * 20, (state.page + 1) * 20);
  }, [filteredSaved, offers, state.page, state.saved, state.sort]);
  const selectedId = mobileOfferId ?? state.selected ?? offers[0]?.id;
  const selectedQuery = usePublicOffer(selectedId);
  const similar = useSimilarOffers(selectedId);
  const latestNews = usePublicNews(undefined, "", 0);
  const latestOffers = useQuery({ queryKey: ["job-board-latest-offers"], queryFn: () => api.publicOffers({ page: 0, size: 3, sort: "recent" }), staleTime: 60_000 });
  const newsPage = useQuery({
    queryKey: queryKeys.publicNews(state.category, state.q, state.page),
    queryFn: () => api.publicNews({ page: state.page, size: 9, category: state.category, q: state.q || undefined }),
    enabled: state.tab === "actualites", placeholderData: keepPreviousData,
  });
  const detailRef = useRef<HTMLElement>(null);
  const listRef = useRef<HTMLUListElement>(null);
  const appliedIds = useMemo(() => new Set((applications.data ?? []).map((item) => item.offerId)), [applications.data]);
  const myCandidate = candidates.data?.find((item) => item.email.toLocaleLowerCase() === auth.email.toLocaleLowerCase());

  const updateState = useCallback((patch: Partial<ReturnType<typeof parseJobBoardState>>, replace = true) => {
    setSearchParams(serializeJobBoardState({ ...parseJobBoardState(searchParams), ...patch }), { replace });
  }, [searchParams, setSearchParams]);

  useEffect(() => {
    const canonical = canonicalizeJobBoardParams(searchParams);
    if (canonical.toString() !== searchParams.toString()) setSearchParams(canonical, { replace: true });
  }, [searchParams, setSearchParams]);

  useEffect(() => { setSearchDraft(state.q); }, [state.q]);
  useEffect(() => {
    if (searchDraft === state.q) return;
    const timer = window.setTimeout(() => {
      const q = searchDraft.trim().slice(0, 100);
      updateState({ q, sort: q ? "relevance" : "recent", page: 0, selected: undefined });
      if (q) {
        const next = addRecentSearch(localStorage.getItem(RECENT_SEARCHES_KEY), q);
        localStorage.setItem(RECENT_SEARCHES_KEY, JSON.stringify(next)); setRecentSearches(next);
      }
    }, 300);
    return () => window.clearTimeout(timer);
  }, [searchDraft, state.q, updateState]);
  useEffect(() => { localStorage.setItem(SAVED_OFFERS_KEY, JSON.stringify(savedIds)); }, [savedIds]);
  useEffect(() => { localStorage.setItem(RECENT_SEARCHES_KEY, JSON.stringify(recentSearches)); }, [recentSearches]);
  useEffect(() => {
    if (!savedIds.length) return;
    let active = true;
    void Promise.all(savedIds.map(async (id) => {
      try { await api.publicOffer(id); return id; }
      catch (error) { return error instanceof Error && "status" in error && error.status === 404 ? undefined : id; }
    })).then((existing) => { if (active) setSavedIds((current) => {
      const next = pruneSavedOfferIds(current, new Set(existing.filter((id): id is number => id !== undefined)));
      return next.length === current.length && next.every((id, index) => id === current[index]) ? current : next;
    }); });
    return () => { active = false; };
  }, [savedIds]);
  useEffect(() => {
    if (state.selected || mobileOfferId || !offers.length || state.tab !== "offres") return;
    updateState({ selected: offers[0].id });
  }, [mobileOfferId, offers, state.selected, state.tab, updateState]);
  useEffect(() => {
    if (!facets.data || !state.skills.length) return;
    const known = new Set(facets.data.skills.map((facet) => facet.skill.toLocaleLowerCase()));
    const skills = state.skills.filter((skill) => known.has(skill.toLocaleLowerCase()));
    if (skills.length !== state.skills.length) updateState({ skills, page: 0 });
  }, [facets.data, state.skills, updateState]);
  useEffect(() => {
    if (mobileOfferId) window.scrollTo(0, 0);
    else {
      window.scrollTo(0, Number(sessionStorage.getItem("recruithub:job-board:scroll") ?? 0));
      sessionStorage.removeItem("recruithub:job-board:scroll");
    }
  }, [mobileOfferId]);
  useEffect(() => { if (mobileOfferId && selectedQuery.data) detailRef.current?.focus(); }, [mobileOfferId, selectedQuery.data]);
  useEffect(() => {
    const title = state.tab === "actualites" ? "Actualités emploi" : "Offres d’emploi";
    const description = state.tab === "actualites" ? "Conseils et actualités pour votre recherche d’emploi." : "Explorez les offres publiées sur RecruitHub.";
    document.title = `${title} · RecruitHub`;
    let meta = document.querySelector<HTMLMetaElement>('meta[name="description"]');
    if (!meta) { meta = document.createElement("meta"); meta.name = "description"; document.head.append(meta); }
    meta.content = description;
    for (const [property, content] of [["og:title", `${title} · RecruitHub`], ["og:description", description]] as const) {
      let tag = document.querySelector<HTMLMetaElement>(`meta[property="${property}"]`);
      if (!tag) { tag = document.createElement("meta"); tag.setAttribute("property", property); document.head.append(tag); }
      tag.content = content;
    }
    document.documentElement.lang = "fr";
  }, [state.tab]);

  function selectOffer(offer: PublicOffer, mobile = false) {
    if (mobile) {
      sessionStorage.setItem("recruithub:job-board:scroll", String(window.scrollY));
      navigate(`${routes.jobBoardOffer(offer.id)}?${serializeJobBoardState({ ...state, selected: offer.id })}`);
    } else {
      updateState({ selected: offer.id }, false);
      window.setTimeout(() => detailRef.current?.focus(), 0);
    }
  }
  function toggleSkill(skill: string) {
    const next = state.skills.some((item) => item.toLocaleLowerCase() === skill.toLocaleLowerCase())
      ? state.skills.filter((item) => item.toLocaleLowerCase() !== skill.toLocaleLowerCase()) : [...state.skills, skill].slice(0, 10);
    updateState({ skills: next, page: 0, selected: undefined });
  }
  function resetFilters() {
    setSearchDraft("");
    setSearchParams(serializeJobBoardState({ q: "", skills: [], exp: "", sort: "recent", page: 0, tab: state.tab, saved: false, category: undefined }));
  }
  function applyFor(offer: PublicOffer) {
    const returnTo = `${routes.jobBoard}?${serializeJobBoardState({ ...state, selected: offer.id })}`;
    if (auth.role === "admin" || auth.role === "recruiter") { navigate("/offers"); return; }
    if (appliedIds.has(offer.id)) { navigate("/applications"); return; }
    if (!auth.authenticated) { if (auth.available) auth.login(returnTo); return; }
    if (isCandidate && candidates.isLoading) { toast.notify("error", "Profil en cours de chargement", "Réessayez dans un instant."); return; }
    if (!myCandidate) { navigate(`/candidates?returnTo=${encodeURIComponent(returnTo)}`); return; }
    navigate(`/applications?offerId=${offer.id}`);
  }
  function toggleSaved(id: number) { setSavedIds((current) => current.includes(id) ? current.filter((item) => item !== id) : [id, ...current].slice(0, 100)); }
  async function share(offer: PublicOffer) {
    const url = `${window.location.origin}${routes.jobBoard}?${serializeJobBoardState({ ...state, selected: offer.id })}`;
    try { await navigator.clipboard.writeText(url); toast.notify("success", "Lien copié", "Vous pouvez partager cette offre."); }
    catch { toast.notify("error", "Copie impossible", "Copiez l’adresse depuis votre navigateur."); }
  }
  function onListKeyDown(event: KeyboardEvent<HTMLUListElement>) {
    if (!["ArrowDown", "ArrowUp", "Enter"].includes(event.key)) return;
    const buttons = [...(listRef.current?.querySelectorAll<HTMLButtonElement>("[role=option]") ?? [])];
    const index = buttons.indexOf(document.activeElement as HTMLButtonElement);
    if (event.key === "Enter" && index >= 0) { event.preventDefault(); buttons[index].click(); }
    else if (event.key === "ArrowDown" || event.key === "ArrowUp") { event.preventDefault(); buttons[(index + (event.key === "ArrowDown" ? 1 : -1) + buttons.length) % buttons.length]?.focus(); }
  }

  const newsTab = state.tab === "actualites";
  const newsPosts = newsPage.data?.content ?? [];
  const allNewsCount = latestNews.data?.pages[0]?.totalElements;
  if (mobileOfferId) return <main aria-label="Détail de l’offre" className="job-mobile-detail">
    <button className="job-back" onClick={() => navigate(`${routes.jobBoard}?${serializeJobBoardState({ ...state, selected: mobileOfferId })}`)} type="button"><ArrowLeft size={17} />Retour aux offres</button>
    {selectedQuery.isLoading ? <Skeleton rows={5} /> : selectedQuery.isError || !selectedQuery.data ? <EmptyState title="Offre introuvable" description="Cette offre n’est peut-être plus disponible." /> : <OfferDetail detailRef={detailRef} offer={selectedQuery.data} applied={appliedIds.has(mobileOfferId)} saved={savedIds.includes(mobileOfferId)} onApply={applyFor} onSave={toggleSaved} onShare={() => void share(selectedQuery.data!)} similar={similar.data ?? []} similarLoading={similar.isLoading} onSelectSimilar={(item) => selectOffer(item, true)} />}
  </main>;

  return <main className="job-board-page">
    <header className="job-board-header"><Link aria-label="RecruitHub, accueil" className="job-board-brand" to="/"><span className="brand-mark"><span /><span /><span /></span><strong>Recruit<span>Hub</span></strong></Link><nav aria-label="Navigation emploi"><Link to="/">Accueil</Link><Link className="is-active" to={routes.jobBoard}>Offres d’emploi</Link>{auth.authenticated ? <Link to="/dashboard">Mon espace</Link> : <button className="button button-quiet" disabled={!auth.available} onClick={() => auth.login(`${routes.jobBoard}?${serializeJobBoardState(state)}`)} type="button">Se connecter</button>}</nav></header>
    <section aria-labelledby="job-search-title" className="job-search-hero"><p className="eyebrow">LE BON POSTE COMMENCE ICI</p><h1 id="job-search-title">Trouvez votre prochaine opportunité.</h1>
      <form className="job-search-form" onSubmit={(event) => { event.preventDefault(); const q = searchDraft.trim(); updateState({ q, sort: q ? "relevance" : "recent", page: 0 }); }}>
        <label className="job-search-input"><Search size={20} /><span className="sr-only">Métier, compétence ou mot-clé</span><input autoComplete="off" onChange={(event) => setSearchDraft(event.target.value)} placeholder="Métier, compétence ou mot-clé" value={searchDraft} /></label><button className="button button-primary button-large" type="submit">Rechercher<ArrowRight size={16} /></button>
      </form>
      {!!facets.data?.skills.length && <div className="job-popular"><span>Compétences populaires</span>{facets.data.skills.slice(0, 6).map((facet) => <button key={facet.skill} onClick={() => { setSearchDraft(facet.skill); updateState({ q: facet.skill, sort: "relevance", page: 0 }); }} type="button">{facet.skill}</button>)}</div>}
      {!!recentSearches.length && <div className="job-recent"><span>Recherches récentes</span>{recentSearches.map((query) => <button key={query} onClick={() => { setSearchDraft(query); updateState({ q: query, sort: "relevance", page: 0 }); }} type="button">{query}</button>)}<button aria-label="Effacer les recherches récentes" className="clear-recent" onClick={() => setRecentSearches([])} type="button"><X size={14} />Effacer</button></div>}
    </section>
    <div className="job-tabbar"><div aria-label="Contenus de l’espace emploi" className="job-tab-group" role="tablist"><button aria-selected={!newsTab} id="tab-offres" onClick={() => updateState({ tab: "offres", page: 0, selected: state.selected ?? offers[0]?.id })} role="tab" type="button">Offres <span>{latestOffers.data?.totalElements ?? "…"}</span></button><button aria-selected={newsTab} id="tab-actualites" onClick={() => updateState({ tab: "actualites", page: 0, selected: undefined })} role="tab" type="button">Actualités <span>{allNewsCount ?? "…"}</span></button></div><button className="job-clear-filters" onClick={resetFilters} type="button">Effacer les filtres</button></div>

    {newsTab ? <section aria-labelledby="tab-actualites" className="job-news-tab" role="tabpanel">
      <div className="job-news-toolbar"><div aria-label="Filtrer les actualités par catégorie" className="job-category-pills" role="group">{newsCategories.map((category) => <button aria-pressed={(state.category ?? "ALL") === category} key={category} onClick={() => updateState({ category: category === "ALL" ? undefined : category, page: 0 })} type="button">{category === "ALL" ? "Toutes" : newsCategoryLabels[category]}</button>)}</div><span>{newsPage.data?.totalElements ?? 0} article(s)</span></div>
      {newsPage.isLoading ? <Skeleton rows={4} /> : newsPage.isError ? <div className="public-error" role="alert"><strong>Les actualités n’ont pas pu être chargées.</strong><button className="button button-primary" onClick={() => void newsPage.refetch()} type="button">Réessayer</button></div> : newsPosts.length ? <><div className="job-news-grid">{newsPosts.map((post, index) => <NewsCard featured={index === 0} key={post.id} post={post} />)}</div><PageControls page={state.page} totalPages={newsPage.data?.totalPages ?? 0} onPage={(page) => updateState({ page })} /></> : <EmptyState title="Aucune actualité ne correspond" description="Essayez d’autres mots-clés ou retirez un filtre." action={<button className="button button-quiet" onClick={resetFilters} type="button">Effacer les filtres</button>} />}
      <section className="job-cross-promo"><div><p className="eyebrow">À DÉCOUVRIR AUSSI</p><h2>Les dernières offres</h2></div><div className="job-mini-offers">{(latestOffers.data?.content ?? []).map((offer) => <Link key={offer.id} to={`${routes.jobBoard}?${serializeJobBoardState({ ...state, tab: "offres", selected: offer.id })}`}><BriefcaseBusiness size={16} /><span>{offer.title}</span><ExternalLink size={14} /></Link>)}</div></section>
    </section> : <section aria-labelledby="tab-offres" className="job-offers-tab" role="tabpanel">
      <button aria-expanded={filtersOpen} className="job-mobile-filter-trigger" onClick={() => setFiltersOpen(true)} type="button"><SlidersHorizontal size={16} />Filtrer</button>
      <div className="job-board-columns">
        <aside aria-label="Filtres d’offres" className={`job-filter-panel ${filtersOpen ? "job-filter-open" : ""}`}><div className="job-filter-header"><h2>Filtres</h2><button aria-label="Fermer les filtres" className="icon-button" onClick={() => setFiltersOpen(false)} type="button"><X /></button></div>
          <label className="job-filter-select">Expérience<select onChange={(event) => updateState({ exp: event.target.value as JobBoardExperience | "", page: 0 })} value={state.exp}>{experienceOptions.map((option) => <option key={option.value || "all"} value={option.value}>{option.label}</option>)}</select><ChevronDown size={15} /></label>
          <fieldset className="job-skill-facets"><legend>Compétences</legend>{facets.isLoading ? <Skeleton rows={3} /> : facets.isError ? <p>Filtres de compétences indisponibles.</p> : facets.data?.skills.map(({ skill, count }) => <label key={skill}><input checked={state.skills.some((item) => item.toLocaleLowerCase() === skill.toLocaleLowerCase())} onChange={() => toggleSkill(skill)} type="checkbox" /><span>{skill}</span><small>{count}</small></label>)}</fieldset>
          <fieldset className="job-experience-facets"><legend>Tranches d’expérience</legend>{facets.data?.experience.filter((item) => item.range !== "unknown").map(({ range, count }) => <label key={range}><input checked={state.exp === range} onChange={() => updateState({ exp: state.exp === range ? "" : range as JobBoardExperience, page: 0 })} type="checkbox" /><span>{experienceOptions.find((item) => item.value === range)?.label}</span><small>{count}</small></label>)}</fieldset>
          <label className="job-filter-select">Trier par<select onChange={(event) => updateState({ sort: event.target.value as PublicOfferSort, page: 0 })} value={state.sort}><option value="recent">Plus récentes</option><option disabled={!state.q} value="relevance">Pertinence</option><option value="title">Titre A à Z</option></select><ChevronDown size={15} /></label><label className="job-saved-filter"><input checked={state.saved} onChange={(event) => updateState({ saved: event.target.checked, page: 0 })} type="checkbox" />Enregistrées <small>sur cet appareil</small></label>
        </aside>
        {filtersOpen && <button aria-label="Fermer les filtres" className="job-filter-backdrop" onClick={() => setFiltersOpen(false)} type="button" />}
        <section aria-label="Résultats des offres" className="job-results-column"><div className="job-results-heading"><div><h2>{state.saved ? "Offres enregistrées" : "Offres disponibles"}</h2><p aria-live="polite">{offersQuery.data?.totalElements ?? 0} résultat(s){state.q ? ` pour « ${state.q} »` : ""}</p></div><label className="job-inline-sort">Trier<select onChange={(event) => updateState({ sort: event.target.value as PublicOfferSort, page: 0 })} value={state.sort}><option value="recent">Plus récentes</option><option disabled={!state.q} value="relevance">Pertinence</option><option value="title">Titre A à Z</option></select></label></div>
          {state.saved ? savedOffersQuery.isLoading ? <Skeleton rows={4} /> : savedOffersQuery.isError ? <div className="public-error" role="alert"><strong>Les favoris ne sont pas disponibles.</strong><button className="button button-primary" onClick={() => void savedOffersQuery.refetch()} type="button">Réessayer</button></div> : !listOffers.length ? <EmptyState title="Aucune offre enregistrée ne correspond" description="Enregistrez des offres ou retirez un filtre." action={<button className="button button-quiet" onClick={resetFilters} type="button">Réinitialiser</button>} /> : <><ul aria-label="Offres enregistrées" className="job-result-list" onKeyDown={onListKeyDown} ref={listRef} role="listbox">{listOffers.map((offer, index) => <li key={offer.id} role="presentation"><motion.button aria-selected={offer.id === selectedId} className={`job-result-card ${offer.id === selectedId ? "selected" : ""}`} initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} layout role="option" tabIndex={0} transition={{ delay: Math.min(index, 8) * .025 }} onClick={() => selectOffer(offer, window.matchMedia("(max-width: 900px)").matches)}><span className="job-result-icon"><BriefcaseBusiness size={17} /></span><span className="job-result-content"><strong><Highlight query={state.q} text={offer.title} /></strong><span className="job-result-snippet"><Highlight query={state.q} text={offer.description?.slice(0, 150) ?? "Description non renseignée."} /></span><span className="job-result-tags">{(offer.requiredSkills ?? []).slice(0, 4).map((skill) => <i key={skill}>{skill}</i>)}</span><small>{offer.requiredExperienceYears == null ? "Expérience non précisée" : `${offer.requiredExperienceYears} an${offer.requiredExperienceYears === 1 ? "" : "s"} requis`} · Offre RecruitHub #{offer.id}</small></span><span className="job-result-actions"><Bookmark aria-label="Offre enregistrée" size={16} fill="currentColor" />{appliedIds.has(offer.id) && <b className="applied-badge"><Check size={13} />Déjà postulé</b>}</span></motion.button></li>)}</ul><PageControls page={state.page} totalPages={savedPages} onPage={(page) => updateState({ page, selected: undefined })} /></> : offersQuery.isLoading ? <Skeleton rows={5} /> : offersQuery.isError ? <div className="public-error" role="alert"><strong>Les offres ne sont pas disponibles.</strong><button className="button button-primary" onClick={() => void offersQuery.refetch()} type="button">Réessayer</button></div> : !listOffers.length ? <EmptyState title="Aucune offre ne correspond" description="Essayez de retirer un filtre ou de modifier votre recherche." action={<button className="button button-quiet" onClick={resetFilters} type="button">Réinitialiser</button>} /> : <><ul aria-label="Offres d’emploi" className="job-result-list" onKeyDown={onListKeyDown} ref={listRef} role="listbox">{listOffers.map((offer, index) => <li key={offer.id} role="presentation"><motion.button aria-selected={offer.id === selectedId} className={`job-result-card ${offer.id === selectedId ? "selected" : ""}`} initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} layout role="option" tabIndex={0} transition={{ delay: Math.min(index, 8) * .025 }} onClick={() => selectOffer(offer, window.matchMedia("(max-width: 900px)").matches)}><span className="job-result-icon"><BriefcaseBusiness size={17} /></span><span className="job-result-content"><strong><Highlight query={state.q} text={offer.title} /></strong><span className="job-result-snippet"><Highlight query={state.q} text={offer.description?.slice(0, 150) ?? "Description non renseignée."} /></span><span className="job-result-tags">{(offer.requiredSkills ?? []).slice(0, 4).map((skill) => <i key={skill}>{skill}</i>)}</span><small>{offer.requiredExperienceYears == null ? "Expérience non précisée" : `${offer.requiredExperienceYears} an${offer.requiredExperienceYears === 1 ? "" : "s"} requis`} · Offre RecruitHub #{offer.id}</small></span><span className="job-result-actions">{appliedIds.has(offer.id) && <b className="applied-badge"><Check size={13} />Déjà postulé</b>}{savedIds.includes(offer.id) && <Bookmark aria-label="Offre enregistrée" size={16} fill="currentColor" />}</span></motion.button></li>)}</ul><PageControls page={state.page} totalPages={offersQuery.data?.totalPages ?? 0} onPage={(page) => updateState({ page, selected: undefined })} /></>}
        </section>
        <aside aria-label="Détail de l’offre sélectionnée" className="job-detail-column">{selectedQuery.isLoading ? <Skeleton rows={5} /> : selectedQuery.isError || !selectedQuery.data ? <EmptyState title="Choisissez une offre" description="Sélectionnez une offre dans la liste pour consulter son détail." /> : <OfferDetail detailRef={detailRef} offer={selectedQuery.data} applied={appliedIds.has(selectedQuery.data.id)} saved={savedIds.includes(selectedQuery.data.id)} onApply={applyFor} onSave={toggleSaved} onShare={() => void share(selectedQuery.data!)} similar={similar.data ?? []} similarLoading={similar.isLoading} onSelectSimilar={(item) => updateState({ selected: item.id })} />}
          <section className="job-read-panel"><p className="eyebrow">À LIRE</p><h2>Conseils & actualités</h2>{latestNews.isError ? <p>Les articles ne sont pas disponibles actuellement.</p> : latestNews.data?.pages[0]?.content.slice(0, 3).map((post) => <Link key={post.id} to={`/actualites/${post.id}`}><span>{newsCategoryLabels[post.category]}</span><strong>{post.title}</strong><ArrowRight size={14} /></Link>)}<Link className="job-all-news" to={`${routes.jobBoard}?${serializeJobBoardState({ ...state, tab: "actualites" })}`}>Voir toutes les actualités<ArrowRight size={14} /></Link></section>
        </aside>
      </div>
    </section>}
    <footer className="job-board-footer"><Link to="/">RecruitHub</Link><span>Les informations affichées proviennent des données publiées dans RecruitHub.</span></footer>
  </main>;
}

function OfferDetail({ offer, applied, saved, onApply, onSave, onShare, similar, similarLoading, onSelectSimilar, detailRef }: {
  offer: PublicOffer; applied: boolean; saved: boolean; onApply: (offer: PublicOffer) => void;
  onSave: (id: number) => void; onShare: () => void; similar: PublicOffer[]; similarLoading: boolean;
  onSelectSimilar: (offer: PublicOffer) => void; detailRef?: Ref<HTMLElement>;
}) {
  const auth = useAuth(); const [copied, setCopied] = useState(false);
  async function share() { await onShare(); setCopied(true); window.setTimeout(() => setCopied(false), 1800); }
  const jsonLd = JSON.stringify({ "@context": "https://schema.org", "@type": "JobPosting", title: offer.title, ...(offer.description ? { description: offer.description } : {}) }).replace(/</g, "\\u003c");
  return <article className="job-detail-card" ref={detailRef} tabIndex={-1}><script type="application/ld+json">{jsonLd}</script>
    <div className="job-detail-cover"><span className="job-detail-orbit" /><span className="job-result-icon"><BriefcaseBusiness size={21} /></span><small>OFFRE RECRITHUB · #{offer.id}</small></div>
    <div className="job-detail-body"><p className="eyebrow">OPPORTUNITÉ PROFESSIONNELLE</p><h2>{offer.title}</h2><div className="job-detail-meta"><span><Clock3 size={15} />{offer.requiredExperienceYears == null ? "Expérience non précisée" : `${offer.requiredExperienceYears} an${offer.requiredExperienceYears === 1 ? "" : "s"} d’expérience requise`}</span></div>
      <section><h3>Description</h3><p className="job-detail-description">{offer.description || "Aucune description n’a été renseignée pour cette offre."}</p></section><section><h3>Compétences requises</h3>{offer.requiredSkills?.length ? <div className="job-detail-skills">{offer.requiredSkills.map((skill) => <span key={skill}>{skill}</span>)}</div> : <p>Les compétences ne sont pas précisées.</p>}</section>
      <div className="job-primary-actions"><button className="button button-primary button-large" disabled={!auth.available && !auth.authenticated} onClick={() => onApply(offer)} type="button">{auth.role === "recruiter" || auth.role === "admin" ? "Voir dans la gestion" : applied ? "Voir ma candidature" : "Postuler"}<ArrowRight size={16} /></button>{applied && <span className="applied-badge"><Check size={13} />Déjà postulé</span>}</div>
      <div className="job-secondary-actions"><button aria-pressed={saved} className={`button button-quiet ${saved ? "is-saved" : ""}`} onClick={() => onSave(offer.id)} type="button"><Bookmark size={15} fill={saved ? "currentColor" : "none"} />{saved ? "Enregistrée" : "Enregistrer"}</button><button className="button button-quiet" onClick={() => void share()} type="button">{copied ? <Check size={15} /> : <Copy size={15} />}{copied ? "Lien copié" : "Partager"}</button></div><p className="job-local-save-note"><Heart size={13} />Les offres enregistrées restent sur cet appareil uniquement.</p>
      <section className="similar-offers"><h3>Offres similaires</h3>{similarLoading ? <Skeleton rows={2} /> : similar.length ? similar.map((item) => <button key={item.id} onClick={() => onSelectSimilar(item)} type="button"><span>{item.title}</span><small>{item.requiredSkills?.slice(0, 2).join(" · ")}</small><ArrowRight size={14} /></button>) : <p>Aucune offre similaire pour le moment.</p>}</section>
    </div>
  </article>;
}

function PageControls({ page, totalPages, onPage }: { page: number; totalPages: number; onPage: (page: number) => void }) {
  if (totalPages < 2) return null;
  return <nav aria-label="Pagination des résultats" className="job-pagination"><button className="button button-quiet" disabled={page === 0} onClick={() => onPage(page - 1)} type="button"><ArrowLeft size={14} />Précédent</button><span>Page {page + 1} sur {totalPages}</span><button className="button button-quiet" disabled={page + 1 >= totalPages} onClick={() => onPage(page + 1)} type="button">Suivant<ArrowRight size={14} /></button></nav>;
}

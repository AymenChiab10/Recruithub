import { useState } from "react";
import { ArrowDown, ArrowRight, Bookmark, CalendarDays, Newspaper } from "lucide-react";
import { Link } from "react-router-dom";
import { usePublicNews } from "../api/queries";
import type { NewsCategory, NewsPost } from "../api/types";
import { EmptyState, Skeleton } from "./Feedback";
import { estimateReadingMinutes } from "../lib/news";
import { newsCategoryLabels } from "../lib/news";

const categories: Array<NewsCategory | "ALL"> = ["ALL", "ANNONCE", "CONSEIL", "EVENEMENT", "PLATEFORME"];

export function NewsCard({ post, featured = false }: { post: NewsPost; featured?: boolean }) {
  return <article className={`news-card ${featured ? "news-card-featured" : ""}`}>
    <div className="news-card-art" aria-hidden="true"><span><Newspaper size={27} /></span><i /><i /><i /></div>
    <div className="news-card-copy">
      <div className="news-meta"><span className={`news-category news-category-${post.category.toLowerCase()}`}>{newsCategoryLabels[post.category]}</span>{post.pinned && <span className="news-pinned"><Bookmark size={13} fill="currentColor" /> À la une</span>}</div>
      <Link className="news-card-title" to={`/actualites/${post.id}`}><h3>{post.title}</h3></Link>
      <p>{post.summary}</p>
      <div className="news-card-footer"><span><CalendarDays size={14} />{post.publishedAt ? new Intl.DateTimeFormat("fr-FR", { day: "numeric", month: "long", year: "numeric" }).format(new Date(post.publishedAt)) : ""}</span><span>{estimateReadingMinutes(post.content)} min de lecture</span><Link aria-label={`Lire ${post.title}`} to={`/actualites/${post.id}`}><ArrowRight size={16} /></Link></div>
    </div>
  </article>;
}

export function NewsSection({ preview = false }: { preview?: boolean }) {
  const [category, setCategory] = useState<NewsCategory | undefined>();
  const query = usePublicNews(category, "", 0, preview ? 3 : 9);
  const allItems = query.data?.pages.flatMap((page) => page.content) ?? [];
  const items = preview ? allItems.slice(0, 3) : allItems;
  const featured = items[0];
  return <section aria-labelledby="news-title" className="landing-section news-section" id="actualites">
    <div className="section-wrap">
      <div className="section-heading-row"><div><p className="eyebrow">LE JOURNAL RECRUITHUB</p><h2 id="news-title">Des idées pour la suite.</h2><p>Conseils, nouvelles de la plateforme et rendez-vous à venir.</p></div><span className="decorative-number">NEWS</span></div>
      {!preview && <div aria-label="Filtrer les actualités" className="news-filters" role="group">{categories.map((item) => <button aria-pressed={(category ?? "ALL") === item} className={`filter-chip ${(category ?? "ALL") === item ? "selected" : ""}`} key={item} onClick={() => setCategory(item === "ALL" ? undefined : item)} type="button">{item === "ALL" ? "Tout voir" : newsCategoryLabels[item]}</button>)}</div>}
      {query.isLoading ? <Skeleton rows={3} /> : query.isError ? <div className="public-error" role="alert"><strong>Les actualités ne sont pas disponibles.</strong><p>La consultation des offres reste accessible.</p><button className="button button-primary" onClick={() => void query.refetch()} type="button">Réessayer</button></div> : !items.length ? <EmptyState title="Aucune actualité pour le moment" description="Les prochains articles apparaîtront ici." /> : <>
        <div className="news-grid">{featured && <NewsCard featured post={featured} />}{items.slice(1).map((post) => <NewsCard key={post.id} post={post} />)}</div>
        {preview ? <div className="load-more-row"><Link className="button button-glass" to="/emploi?tab=actualites">Voir toutes les actualités<ArrowRight size={15} /></Link></div> : query.hasNextPage && <div className="load-more-row"><button className="button button-glass" disabled={query.isFetchingNextPage} onClick={() => void query.fetchNextPage()} type="button">Charger plus d’actualités<ArrowDown size={15} /></button></div>}
      </>}
    </div>
  </section>;
}

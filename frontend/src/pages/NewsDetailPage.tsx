import { useEffect, useState } from "react";
import { ArrowLeft, ArrowUp, CalendarDays, Clock3, Link2 } from "lucide-react";
import { Link, useParams } from "react-router-dom";
import { usePublicNews, usePublicNewsPost } from "../api/queries";
import { EmptyState, Skeleton } from "../components/Feedback";
import { NewsCard } from "../components/NewsSection";
import { SafeMarkdown } from "../components/SafeMarkdown";
import { estimateReadingMinutes, newsCategoryLabels } from "../lib/news";

export function NewsDetailPage() {
  const idParam = useParams().id;
  const id = idParam && /^\d+$/.test(idParam) ? Number(idParam) : undefined;
  const post = usePublicNewsPost(id);
  const relatedQuery = usePublicNews(post.data?.category);
  const [progress, setProgress] = useState(0);
  useEffect(() => {
    const update = () => {
      const max = document.documentElement.scrollHeight - window.innerHeight;
      setProgress(max > 0 ? Math.min(100, (window.scrollY / max) * 100) : 0);
    };
    window.addEventListener("scroll", update, { passive: true }); update();
    return () => window.removeEventListener("scroll", update);
  }, []);
  useEffect(() => {
    document.title = post.data ? `${post.data.title} · Actualités RecruitHub` : "Actualités · RecruitHub";
    const description = document.querySelector('meta[name="description"]');
    if (post.data) description?.setAttribute("content", post.data.summary);
  }, [post.data]);
  const copyLink = async () => {
    await navigator.clipboard?.writeText(window.location.href);
  };
  if (post.isLoading) return <main className="news-detail-shell"><Skeleton rows={5} /></main>;
  if (post.isError || !post.data) return <main className="news-detail-shell"><EmptyState title="Cette actualité est introuvable" description="Elle a peut-être été dépubliée ou supprimée." action={<Link className="button button-primary" to="/#actualites">Retour aux actualités</Link>} /></main>;
  const article = post.data;
  const related = (relatedQuery.data?.pages.flatMap((page) => page.content) ?? []).filter((item) => item.id !== article.id).slice(0, 3);
  return <main className="news-detail-shell">
    <div aria-hidden="true" className="reading-progress" style={{ width: `${progress}%` }} />
    <Link className="back-link" to="/#actualites"><ArrowLeft size={15} /> Toutes les actualités</Link>
    <article className="news-article">
      <header className="news-article-header"><span className={`news-category news-category-${article.category.toLowerCase()}`}>{newsCategoryLabels[article.category]}</span><h1>{article.title}</h1><p className="news-article-summary">{article.summary}</p>
        <div className="news-article-byline"><span>Par {article.authorName}</span><span><CalendarDays size={15} />{article.publishedAt ? new Intl.DateTimeFormat("fr-FR", { day: "numeric", month: "long", year: "numeric" }).format(new Date(article.publishedAt)) : ""}</span><span><Clock3 size={15} />{estimateReadingMinutes(article.content)} min de lecture</span><button aria-label="Copier le lien de l’article" className="icon-button" onClick={() => void copyLink()} type="button"><Link2 size={16} /></button></div>
      </header>
      <SafeMarkdown content={article.content} />
      <a className="back-to-top" href="#top" onClick={(event) => { event.preventDefault(); window.scrollTo({ top: 0, behavior: window.matchMedia("(prefers-reduced-motion: reduce)").matches ? "instant" : "smooth" }); }}><ArrowUp size={15} />Haut de page</a>
    </article>
    {!!related.length && <section aria-labelledby="related-title" className="related-news"><h2 id="related-title">À lire aussi</h2><div className="news-grid">{related.map((item) => <NewsCard key={item.id} post={item} />)}</div></section>}
  </main>;
}

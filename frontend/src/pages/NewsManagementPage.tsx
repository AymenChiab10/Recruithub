import { useEffect, useMemo, useState } from "react";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { zodResolver } from "@hookform/resolvers/zod";
import { useForm } from "react-hook-form";
import { z } from "zod";
import { ArrowUpRight, Eye, FilePlus2, Pencil, Plus, Send, Trash2, Undo2 } from "lucide-react";
import { Link } from "react-router-dom";
import { api } from "../api/api";
import { queryKeys, useNewsManagement } from "../api/queries";
import type { NewsManagement, NewsStatus, NewsUpsert } from "../api/types";
import type { NewsCategory } from "../api/types";
import { ConfirmDialog } from "../components/ConfirmDialog";
import { ErrorBanner, Skeleton } from "../components/Feedback";
import { PageHeader } from "../components/PageHeader";
import { SafeMarkdown } from "../components/SafeMarkdown";
import { SidePanel } from "../components/SidePanel";
import { useToast } from "../hooks/useToast";
import { getFriendlyError } from "../lib/errors";

const schema = z.object({
  title: z.string().trim().min(5, "Au moins 5 caractères.").max(150, "150 caractères maximum."),
  summary: z.string().trim().min(10, "Au moins 10 caractères.").max(300, "300 caractères maximum."),
  content: z.string().trim().min(1, "Le contenu est obligatoire.").max(20000, "20 000 caractères maximum."),
  category: z.enum(["ANNONCE", "CONSEIL", "EVENEMENT", "PLATEFORME"]),
  pinned: z.boolean(),
});
const empty: NewsUpsert = { title: "", summary: "", content: "", category: "PLATEFORME", pinned: false };

export function NewsManagementPage() {
  const queryClient = useQueryClient();
  const toast = useToast();
  const query = useNewsManagement();
  const posts = useMemo(() => query.data ?? [], [query.data]);
  const [editor, setEditor] = useState<NewsManagement | "new" | null>(null);
  const [remove, setRemove] = useState<NewsManagement | null>(null);
  const [filter, setFilter] = useState<NewsStatus | "ALL">("ALL");
  const [search, setSearch] = useState("");
  const [categoryFilter, setCategoryFilter] = useState<NewsCategory | "ALL">("ALL");
  const form = useForm<NewsUpsert>({ resolver: zodResolver(schema), defaultValues: empty });
  useEffect(() => {
    if (editor === "new") form.reset(empty);
    else if (editor) form.reset({ title: editor.title, summary: editor.summary, content: editor.content, category: editor.category, pinned: editor.pinned });
  }, [editor, form]);
  useEffect(() => {
    if (!form.formState.isDirty) return;
    const warn = (event: BeforeUnloadEvent) => { event.preventDefault(); event.returnValue = ""; };
    window.addEventListener("beforeunload", warn);
    return () => window.removeEventListener("beforeunload", warn);
  }, [form.formState.isDirty]);
  const filtered = useMemo(() => posts.filter((item) => (filter === "ALL" || item.status === filter) && (categoryFilter === "ALL" || item.category === categoryFilter) && `${item.title} ${item.summary}`.toLocaleLowerCase("fr").includes(search.toLocaleLowerCase("fr"))), [posts, filter, categoryFilter, search]);
  const refresh = async () => { await queryClient.invalidateQueries({ queryKey: queryKeys.news }); await queryClient.invalidateQueries({ queryKey: ["public-news"] }); };
  const save = useMutation({ mutationFn: (value: NewsUpsert) => editor === "new" ? api.createNews(value) : api.updateNews(editor!.id, value), onSuccess: async () => { await refresh(); toast.notify("success", editor === "new" ? "Brouillon créé." : "Actualité enregistrée."); setEditor(null); }, onError: (error) => toast.notify("error", "Enregistrement impossible", getFriendlyError(error)) });
  const publish = useMutation({ mutationFn: ({ id, action }: { id: number; action: "publish" | "unpublish" }) => action === "publish" ? api.publishNews(id) : api.unpublishNews(id), onSuccess: async (_, variables) => { await refresh(); toast.notify("success", variables.action === "publish" ? "Actualité publiée." : "Actualité dépubliée."); }, onError: (error) => toast.notify("error", "Action impossible", getFriendlyError(error)) });
  const deletion = useMutation({ mutationFn: (id: number) => api.deleteNews(id), onSuccess: async () => { await refresh(); toast.notify("success", "Actualité supprimée."); setRemove(null); }, onError: (error) => toast.notify("error", "Suppression impossible", getFriendlyError(error)) });
  const closeEditor = () => { if (!form.formState.isDirty || window.confirm("Abandonner les modifications non enregistrées ?")) setEditor(null); };
  return <section>
    <PageHeader eyebrow="CONTENU ÉDITORIAL" title="Actualités" description="Rédigez et publiez les nouvelles visibles sur la page d’accueil." actions={<button className="button button-primary" onClick={() => setEditor("new")} type="button"><Plus size={15} />Nouvel article</button>} />
    {query.isError && <ErrorBanner error={query.error} retry={() => void query.refetch()} />}
    <div className="news-management-toolbar"><div className="segmented-control" aria-label="Filtrer les articles">{(["ALL", "DRAFT", "PUBLISHED"] as const).map((status) => <button aria-pressed={filter === status} key={status} onClick={() => setFilter(status)} type="button">{status === "ALL" ? "Tous" : status === "DRAFT" ? "Brouillons" : "Publiés"}<span>{status === "ALL" ? posts.length : posts.filter((item) => item.status === status).length}</span></button>)}</div><input aria-label="Rechercher un article" onChange={(event) => setSearch(event.target.value)} placeholder="Rechercher un titre…" type="search" value={search} /><select aria-label="Filtrer par catégorie" onChange={(event) => setCategoryFilter(event.target.value as NewsCategory | "ALL")} value={categoryFilter}><option value="ALL">Toutes les catégories</option><option value="ANNONCE">Annonce</option><option value="CONSEIL">Conseil</option><option value="EVENEMENT">Événement</option><option value="PLATEFORME">Plateforme</option></select><Link className="subtle-link" to="/#actualites">Voir la page publique <ArrowUpRight size={14} /></Link></div>
    {query.isLoading ? <Skeleton rows={4} /> : filtered.length ? <div className="news-management-list">{filtered.map((post) => <article className="glass-card news-management-row" key={post.id}><div className="news-management-status"><span className={`status-pill status-${post.status.toLowerCase()}`}>{post.status === "DRAFT" ? "Brouillon" : "Publié"}</span>{post.pinned && <span className="news-pinned">À la une</span>}</div><div className="news-management-copy"><h2>{post.title}</h2><p>{post.summary}</p><span>{post.category} · modifié le {new Intl.DateTimeFormat("fr-FR", { dateStyle: "medium" }).format(new Date(post.updatedAt))}</span></div><div className="news-management-actions"><button aria-label={`Modifier ${post.title}`} className="icon-button" onClick={() => setEditor(post)} type="button"><Pencil size={16} /></button>{post.status === "DRAFT" ? <button className="button button-primary" disabled={publish.isPending} onClick={() => publish.mutate({ id: post.id, action: "publish" })} type="button"><Send size={14} />Publier</button> : <button className="button button-quiet" disabled={publish.isPending} onClick={() => publish.mutate({ id: post.id, action: "unpublish" })} type="button"><Undo2 size={14} />Dépublier</button>}{post.status === "PUBLISHED" && <Link aria-label={`Voir ${post.title}`} className="icon-button" to={`/actualites/${post.id}`}><Eye size={16} /></Link>}<button aria-label={`Supprimer ${post.title}`} className="icon-button danger-icon" onClick={() => setRemove(post)} type="button"><Trash2 size={16} /></button></div></article>)}</div> : <div className="glass-card news-empty"><FilePlus2 size={24} /><h2>Aucun article dans cette vue</h2><p>Créez un brouillon, puis publiez-le quand il est prêt.</p><button className="button button-primary" onClick={() => setEditor("new")} type="button">Créer un article</button></div>}
    <SidePanel description="Le texte est stocké en Markdown brut et rendu sans HTML. Les images distantes ne sont pas affichées." onClose={closeEditor} open={editor !== null} title={editor === "new" ? "Nouvelle actualité" : "Modifier l’actualité"}>
      <form className="news-editor" onSubmit={form.handleSubmit((value) => save.mutate(value))}>
        <label>Titre<input maxLength={150} {...form.register("title")} />{form.formState.errors.title && <small role="alert">{form.formState.errors.title.message}</small>}</label><span className="field-count">{form.watch("title").length}/150</span>
        <label>Résumé<textarea maxLength={300} rows={3} {...form.register("summary")} />{form.formState.errors.summary && <small role="alert">{form.formState.errors.summary.message}</small>}</label><span className="field-count">{form.watch("summary").length}/300</span>
        <label>Catégorie<select {...form.register("category")}><option value="ANNONCE">Annonce</option><option value="CONSEIL">Conseil</option><option value="EVENEMENT">Événement</option><option value="PLATEFORME">Plateforme</option></select></label>
        <label>Contenu Markdown<textarea className="markdown-input" maxLength={20000} rows={12} {...form.register("content")} placeholder="# Votre article\n\nÉcrivez en Markdown…" />{form.formState.errors.content && <small role="alert">{form.formState.errors.content.message}</small>}</label><span className="field-count">{form.watch("content").length}/20 000</span>
        <label className="checkbox-field"><input type="checkbox" {...form.register("pinned")} />Mettre à la une</label>
        <section aria-label="Aperçu du contenu" className="markdown-preview"><h3>Aperçu</h3><SafeMarkdown content={form.watch("content")} /></section>
        {save.isError && <p className="form-error" role="alert">{getFriendlyError(save.error)}</p>}
        <div className="button-row"><button className="button button-quiet" onClick={closeEditor} type="button">Annuler</button><button className="button button-primary" disabled={save.isPending} type="submit">{save.isPending ? "Enregistrement…" : "Enregistrer le brouillon"}</button></div>
      </form>
    </SidePanel>
    <ConfirmDialog description={`« ${remove?.title ?? ""} » sera supprimée définitivement.`} onCancel={() => setRemove(null)} onConfirm={() => remove && deletion.mutate(remove.id)} open={remove !== null} pending={deletion.isPending} title="Supprimer cette actualité ?" />
  </section>;
}

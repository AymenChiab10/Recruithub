import { useState } from "react";
import { Download, FileUp, FileText } from "lucide-react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { platformApi } from "../api/platform";
import { useApplications } from "../api/queries";
import { ErrorBanner, Skeleton } from "../components/Feedback";
import { PageHeader } from "../components/PageHeader";
import { useToast } from "../hooks/useToast";
import { getFriendlyError } from "../lib/errors";

const MAX_FILE_SIZE = 10 * 1024 * 1024;

export function DocumentsPage() {
  const queryClient = useQueryClient();
  const { notify } = useToast();
  const applications = useApplications();
  const [applicationId, setApplicationId] = useState("");
  const [file, setFile] = useState<File>();
  const selectedId = Number(applicationId);
  const documents = useQuery({
    queryKey: ["documents", selectedId],
    queryFn: () => platformApi.documents(selectedId),
    enabled: selectedId > 0,
  });
  const upload = useMutation({
    mutationFn: () => {
      if (!file || file.size > MAX_FILE_SIZE) throw new Error("Choisissez un PDF/DOCX de 10 Mio maximum.");
      return platformApi.uploadDocument(selectedId, file);
    },
    onSuccess: async () => {
      notify("success", "Document envoyé", "Le fichier est privé et lié à votre candidature.");
      setFile(undefined);
      await queryClient.invalidateQueries({ queryKey: ["documents", selectedId] });
    },
    onError: (error) => notify("error", "Envoi impossible", getFriendlyError(error)),
  });
  const download = useMutation({
    mutationFn: platformApi.downloadLink,
    onSuccess: (link) => window.open(link.downloadUrl, "_blank", "noopener,noreferrer"),
    onError: (error) => notify("error", "Téléchargement impossible", getFriendlyError(error)),
  });

  return (
    <section>
      <PageHeader
        description="CV PDF/DOCX privés (10 Mio maximum). Chaque lien de téléchargement est signé après vérification de l’accès."
        eyebrow="DOCUMENTS · STOCKAGE S3 PRIVÉ"
        title="Les documents restent à leur place."
      />
      {applications.isError && <ErrorBanner error={applications.error} retry={() => void applications.refetch()} />}
      <div className="glass-card form-card form-stack">
        <label className="field">Candidature
          <select required value={applicationId} onChange={(event) => setApplicationId(event.target.value)}>
            <option value="">Choisir une candidature…</option>
            {(applications.data ?? []).map((application) => (
              <option key={application.id} value={application.id}>#{application.id} · offre #{application.offerId}</option>
            ))}
          </select>
        </label>
        <label className="field">CV ou document
          <input accept=".pdf,.docx,application/pdf,application/vnd.openxmlformats-officedocument.wordprocessingml.document" onChange={(event) => setFile(event.target.files?.[0])} type="file" />
          <span className="field-hint">PDF ou DOCX uniquement, 10 Mio maximum. Vérification du type réel côté serveur.</span>
        </label>
        {file && <span className="chip">{file.name} · {(file.size / 1024 / 1024).toFixed(2)} Mio</span>}
        <button className="button button-primary" disabled={!selectedId || !file || upload.isPending} onClick={() => upload.mutate()} type="button">
          <FileUp size={15} /> {upload.isPending ? "Envoi…" : "Envoyer le document"}
        </button>
      </div>
      <h2 className="section-title">Documents associés</h2>
      {documents.isError && <ErrorBanner error={documents.error} retry={() => void documents.refetch()} />}
      {documents.isLoading && <Skeleton rows={3} />}
      <div className="card-grid">
        {(documents.data ?? []).map((document) => (
          <article className="glass-card entity-card" key={document.id}>
            <div className="entity-card-head">
              <span className="avatar"><FileText size={17} /></span>
              <div className="entity-title"><h3>{document.fileName}</h3><p>{document.contentType}</p></div>
              <button aria-label={`Télécharger ${document.fileName}`} className="icon-action" disabled={download.isPending} onClick={() => download.mutate(document.id)} type="button"><Download size={15} /></button>
            </div>
            <p className="entity-description">{(document.sizeBytes / 1024).toFixed(0)} Ko · ajouté le {new Date(document.uploadedAt).toLocaleString()}</p>
          </article>
        ))}
        {selectedId > 0 && !documents.isLoading && !documents.data?.length && <p className="field-hint">Aucun document pour cette candidature.</p>}
      </div>
    </section>
  );
}

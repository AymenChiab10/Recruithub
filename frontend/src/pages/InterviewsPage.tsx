import { useState } from "react";
import { CalendarClock, Check, CircleX, Plus, Video } from "lucide-react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { platformApi, type InterviewStatus } from "../api/platform";
import { useApplications } from "../api/queries";
import { ErrorBanner, Skeleton } from "../components/Feedback";
import { PageHeader } from "../components/PageHeader";
import { useAuth } from "../auth/useAuth";
import { useToast } from "../hooks/useToast";
import { getFriendlyError } from "../lib/errors";

export function InterviewsPage() {
  const { role } = useAuth();
  const queryClient = useQueryClient();
  const { notify } = useToast();
  const applications = useApplications();
  const interviews = useQuery({ queryKey: ["interviews"], queryFn: platformApi.interviews });
  const [applicationId, setApplicationId] = useState("");
  const [startsAt, setStartsAt] = useState("");
  const [endsAt, setEndsAt] = useState("");
  const [meetingUrl, setMeetingUrl] = useState("");
  const create = useMutation({
    mutationFn: platformApi.createInterview,
    onSuccess: async () => {
      notify("success", "Entretien planifié", "Les participants seront notifiés par e-mail.");
      setApplicationId("");
      setStartsAt("");
      setEndsAt("");
      setMeetingUrl("");
      await queryClient.invalidateQueries({ queryKey: ["interviews"] });
    },
    onError: (error) => notify("error", "Planification impossible", getFriendlyError(error)),
  });
  const changeStatus = useMutation({
    mutationFn: ({ id, status }: { id: number; status: InterviewStatus }) =>
      platformApi.updateInterviewStatus(id, status),
    onSuccess: async () => {
      notify("success", "Statut de l’entretien mis à jour", "Une notification a été envoyée aux participants.");
      await queryClient.invalidateQueries({ queryKey: ["interviews"] });
    },
    onError: (error) => notify("error", "Modification impossible", getFriendlyError(error)),
  });
  const canSchedule = role === "recruiter" || role === "admin";

  function submit(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!applicationId || !startsAt || !endsAt) return;
    create.mutate({
      applicationId: Number(applicationId),
      startsAt: new Date(startsAt).toISOString(),
      endsAt: new Date(endsAt).toISOString(),
      ...(meetingUrl.trim() ? { meetingUrl: meetingUrl.trim() } : {}),
    });
  }

  return (
    <section>
      <PageHeader
        description="Planifiez des échanges en UTC, suivez les confirmations et notifiez chaque participant."
        eyebrow="INTERVIEWS · JWT · RABBITMQ"
        title="Les entretiens, sans zones floues."
      />
      {interviews.isError && <ErrorBanner error={interviews.error} retry={() => void interviews.refetch()} />}
      {canSchedule && (
        <form className="glass-card form-card form-stack" onSubmit={submit}>
          <div className="panel-heading">
            <div><h2>Planifier un entretien</h2><p>Le candidat est déterminé depuis la candidature, pas depuis le navigateur.</p></div>
            <CalendarClock size={19} />
          </div>
          <div className="form-grid">
            <label className="field">Candidature
              <select required value={applicationId} onChange={(event) => setApplicationId(event.target.value)}>
                <option value="">Choisir une candidature…</option>
                {(applications.data ?? []).map((application) => (
                  <option key={application.id} value={application.id}>#{application.id} · offre #{application.offerId}</option>
                ))}
              </select>
            </label>
            <label className="field">Début (heure locale; envoyé en UTC)
              <input required type="datetime-local" value={startsAt} onChange={(event) => setStartsAt(event.target.value)} />
            </label>
            <label className="field">Fin (heure locale; envoyé en UTC)
              <input required type="datetime-local" value={endsAt} onChange={(event) => setEndsAt(event.target.value)} />
            </label>
            <label className="field">Lien de réunion (facultatif)
              <input type="url" value={meetingUrl} onChange={(event) => setMeetingUrl(event.target.value)} placeholder="https://…" />
            </label>
          </div>
          <button className="button button-primary" disabled={create.isPending} type="submit">
            <Plus size={15} /> {create.isPending ? "Planification…" : "Créer l’entretien"}
          </button>
        </form>
      )}
      <h2 className="section-title">Entretiens accessibles à votre compte</h2>
      {interviews.isLoading ? <Skeleton rows={3} /> : (
        <div className="card-grid">
          {(interviews.data ?? []).map((interview) => (
            <article className="glass-card entity-card" key={interview.id}>
              <div className="entity-card-head">
                <span className="avatar"><CalendarClock size={17} /></span>
                <div className="entity-title"><h3>Entretien #{interview.id}</h3><p>Candidature #{interview.applicationId}</p></div>
                <span className="chip chip-green">{interview.status}</span>
              </div>
              <p className="entity-description">{new Date(interview.startsAt).toLocaleString()} – {new Date(interview.endsAt).toLocaleTimeString()}</p>
              <p className="entity-description">Candidat : {interview.candidateEmail}<br />Recruteur : {interview.recruiterEmail}</p>
              {interview.meetingUrl && <a className="button button-quiet" href={interview.meetingUrl} rel="noreferrer" target="_blank"><Video size={14} /> Rejoindre</a>}
              <div className="toolbar-group">
                {interview.status === "CREATED" && (
                  <button className="button button-quiet" onClick={() => changeStatus.mutate({ id: interview.id, status: "CONFIRMED" })} type="button"><Check size={14} /> Confirmer</button>
                )}
                {["CREATED", "CONFIRMED"].includes(interview.status) && (
                  <button className="button button-quiet" onClick={() => changeStatus.mutate({ id: interview.id, status: "CANCELLED" })} type="button"><CircleX size={14} /> Annuler</button>
                )}
                {canSchedule && interview.status === "CONFIRMED" && (
                  <button className="button button-primary" onClick={() => changeStatus.mutate({ id: interview.id, status: "COMPLETED" })} type="button">Terminer</button>
                )}
              </div>
            </article>
          ))}
          {!interviews.isLoading && !interviews.data?.length && <p className="field-hint">Aucun entretien pour le moment.</p>}
        </div>
      )}
    </section>
  );
}

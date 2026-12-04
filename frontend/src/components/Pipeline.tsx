import { Check, Circle, LoaderCircle, TriangleAlert, X } from "lucide-react";
import { motion, useReducedMotion } from "framer-motion";
import type { Application } from "../api/types";
import { getStatusCopy, isRetryableStatus } from "../lib/status";

type StepState = "complete" | "pending" | "warning" | "rejected" | "idle";

function StepIcon({ state, animateCheck = false }: { state: StepState; animateCheck?: boolean }) {
  if (state === "complete") {
    const icon = <Check aria-hidden="true" size={15} />;
    return animateCheck ? (
      <motion.span
        animate={{ scale: 1 }}
        initial={{ scale: 0 }}
        transition={{ duration: 0.28, type: "spring", stiffness: 280, damping: 16 }}
      >
        {icon}
      </motion.span>
    ) : icon;
  }
  if (state === "warning") return <TriangleAlert aria-hidden="true" size={15} />;
  if (state === "rejected") return <X aria-hidden="true" size={15} />;
  if (state === "pending") return <LoaderCircle aria-hidden="true" size={15} />;
  return <Circle aria-hidden="true" size={12} />;
}

export function Pipeline({ application }: { application: Application }) {
  const reduceMotion = useReducedMotion();
  const scoreAvailable = application.score !== null && application.score !== undefined;
  const knownPipelineStatus = [
    "RECEIVED",
    "DIPLOMA_PENDING_VERIFICATION",
    "SCORING_PENDING",
    "DIPLOMA_NOT_FOUND",
    "SCORED",
    "ACCEPTED",
    "REJECTED",
  ].includes(application.status);

  const receipt: StepState =
    application.status === "RECEIVED" ? "complete" : "complete";
  const diploma: StepState =
    application.status === "DIPLOMA_PENDING_VERIFICATION"
      ? "pending"
      : application.status === "DIPLOMA_NOT_FOUND" ||
          (application.status === "SCORING_PENDING" && !application.diplomaVerified)
        ? "warning"
        : application.diplomaVerified
          ? "complete"
          : application.status === "RECEIVED"
            ? "pending"
            : "idle";
  const score: StepState = scoreAvailable
    ? "complete"
    : application.status === "SCORING_PENDING" || application.status === "RECEIVED"
      ? "pending"
      : "idle";
  const decision: StepState =
    application.status === "ACCEPTED"
      ? "complete"
      : application.status === "REJECTED"
        ? "rejected"
        : application.scoringCompleted &&
            (application.status === "SCORED" || application.status === "DIPLOMA_NOT_FOUND")
          ? "pending"
          : "idle";
  const steps = [
    { key: "received", label: "Reçue", protocol: "REST", state: receipt, color: "rest" },
    {
      key: "diploma",
      label: "Diplôme",
      protocol: "SOAP",
      state: diploma,
      color: "soap",
    },
    { key: "score", label: "Score", protocol: "gRPC", state: score, color: "grpc" },
    { key: "decision", label: "Décision", protocol: "GESTION", state: decision, color: "neutral" },
  ] as const;
  const statusDescription = getStatusCopy(application.status).description;

  return (
    <div
      aria-label={`Pipeline de la candidature ${application.id}. ${statusDescription}`}
      className={`pipeline ${knownPipelineStatus ? "" : "pipeline-neutral"}`}
      title={statusDescription}
    >
      {steps.map((step, index) => (
        <div className={`pipeline-step ${step.state} ${step.color}`} key={step.key}>
          <span className="pipeline-node">
            <StepIcon
              animateCheck={step.key === "decision" && step.state === "complete" && !reduceMotion}
              state={step.state}
            />
          </span>
          <span className="pipeline-label">{step.label}</span>
          <span className="pipeline-protocol">{step.protocol}</span>
          {index < steps.length - 1 && (
            <motion.span
              animate={{ scaleX: step.state === "complete" ? 1 : 0.35 }}
              className={`pipeline-link link-${step.color}`}
              initial={{ scaleX: 0.15 }}
              style={{ transformOrigin: "left" }}
            />
          )}
        </div>
      ))}
      {application.status === "DIPLOMA_PENDING_VERIFICATION" && (
        <span className="pipeline-note tone-orange">En attente du registre</span>
      )}
      {application.status === "SCORING_PENDING" && (
        <span className="pipeline-note tone-green">En attente du calcul</span>
      )}
      {application.status === "DIPLOMA_NOT_FOUND" && (
        <span className="pipeline-note tone-orange">Diplôme non vérifié</span>
      )}
      {decision === "pending" && (
        <span className="pipeline-note decision-note tone-neutral">Décision en attente</span>
      )}
      {application.status === "ACCEPTED" && (
        <span className="pipeline-note decision-note tone-neutral">Acceptée</span>
      )}
      {application.status === "REJECTED" && (
        <span className="pipeline-note decision-note tone-neutral">Refusée</span>
      )}
      {!knownPipelineStatus && (
        <span className="pipeline-note tone-neutral">
          Statut supplémentaire : {application.status}
        </span>
      )}
      {isRetryableStatus(application.status) && (
        <span className="polling-note">Actualisation automatique · 5 s</span>
      )}
    </div>
  );
}

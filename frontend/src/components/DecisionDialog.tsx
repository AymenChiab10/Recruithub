import { useEffect, useRef } from "react";
import { motion, useReducedMotion } from "framer-motion";

export interface DecisionTarget {
  applicationId: number;
  decision: "ACCEPTED" | "REJECTED";
}

interface DecisionDialogProps {
  target: DecisionTarget | undefined;
  comment: string;
  pending: boolean;
  onCommentChange: (comment: string) => void;
  onCancel: () => void;
  onConfirm: () => void;
}

export function DecisionDialog({
  target,
  comment,
  pending,
  onCommentChange,
  onCancel,
  onConfirm,
}: DecisionDialogProps) {
  const cancelRef = useRef<HTMLButtonElement>(null);
  const onCancelRef = useRef(onCancel);
  const reduceMotion = useReducedMotion();
  onCancelRef.current = onCancel;

  useEffect(() => {
    const previouslyFocused = document.activeElement;
    cancelRef.current?.focus();
    function handleEscape(event: KeyboardEvent) {
      if (event.key === "Escape") onCancelRef.current();
    }
    document.addEventListener("keydown", handleEscape);
    return () => {
      document.removeEventListener("keydown", handleEscape);
      if (previouslyFocused instanceof HTMLElement) previouslyFocused.focus();
    };
  }, []);

  if (!target) return null;

  const accepting = target.decision === "ACCEPTED";
  const title = accepting ? "Confirmer l’acceptation ?" : "Confirmer le refus ?";
  const transition = reduceMotion ? { duration: 0 } : { duration: 0.16 };

  return (
    <div
      className="confirm-backdrop"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget && !pending) onCancel();
      }}
    >
      <motion.div
        animate={{ opacity: 1, scale: 1 }}
        aria-describedby="decision-dialog-description"
        aria-labelledby="decision-dialog-title"
        aria-modal="true"
        className="confirm-dialog decision-dialog"
        initial={reduceMotion ? false : { opacity: 0, scale: 0.97 }}
        role="alertdialog"
        transition={transition}
      >
        <h2 id="decision-dialog-title">{title}</h2>
        <p id="decision-dialog-description">
          La décision de la candidature #{target.applicationId} est définitive.
        </p>
        <div className="field decision-comment-field">
          <label htmlFor="decision-comment">Commentaire facultatif</label>
          <textarea
            aria-describedby="decision-comment-help"
            id="decision-comment"
            maxLength={500}
            onChange={(event) => onCommentChange(event.target.value)}
            rows={4}
            value={comment}
          />
          <span className="field-hint" id="decision-comment-help">{comment.length}/500 caractères</span>
        </div>
        <div className="button-row">
          <button className="button button-quiet" onClick={onCancel} ref={cancelRef} type="button">
            Annuler
          </button>
          <button
            className={accepting ? "button button-primary" : "button button-danger"}
            disabled={pending}
            onClick={onConfirm}
            type="button"
          >
            {pending ? "Enregistrement…" : accepting ? "Confirmer l’acceptation" : "Confirmer le refus"}
          </button>
        </div>
      </motion.div>
    </div>
  );
}

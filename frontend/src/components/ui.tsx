import { forwardRef, useEffect, type ButtonHTMLAttributes, type InputHTMLAttributes, type ReactNode, type SelectHTMLAttributes } from "react";
import { EmptyState, Skeleton } from "./Feedback";

type ButtonVariant = "primary" | "quiet" | "glass" | "danger";

export const Button = forwardRef<HTMLButtonElement, ButtonHTMLAttributes<HTMLButtonElement> & { variant?: ButtonVariant }>(
  function Button({ className = "", variant = "primary", type = "button", ...props }, ref) {
    return <button {...props} className={`button button-${variant} ${className}`.trim()} ref={ref} type={type} />;
  },
);

export function Card({ children, className = "", ...props }: React.HTMLAttributes<HTMLDivElement>) {
  return <div {...props} className={`glass-card ${className}`.trim()}>{children}</div>;
}

export function Badge({ children, className = "", ...props }: React.HTMLAttributes<HTMLSpanElement>) {
  return <span {...props} className={`status-badge ${className}`.trim()}>{children}</span>;
}

export const Input = forwardRef<HTMLInputElement, InputHTMLAttributes<HTMLInputElement>>(
  function Input({ className = "", ...props }, ref) {
    return <input {...props} className={`ui-input ${className}`.trim()} ref={ref} />;
  },
);

export const Select = forwardRef<HTMLSelectElement, SelectHTMLAttributes<HTMLSelectElement>>(
  function Select({ className = "", ...props }, ref) {
    return <select {...props} className={`ui-select ${className}`.trim()} ref={ref} />;
  },
);

export function Dialog({ open, title, onClose, children }: { open: boolean; title: string; onClose: () => void; children: ReactNode }) {
  useEffect(() => {
    if (!open) return;
    const onKeyDown = (event: KeyboardEvent) => { if (event.key === "Escape") onClose(); };
    document.addEventListener("keydown", onKeyDown);
    return () => document.removeEventListener("keydown", onKeyDown);
  }, [open, onClose]);
  if (!open) return null;
  return <div className="ui-dialog-backdrop" onMouseDown={(event) => { if (event.target === event.currentTarget) onClose(); }}><section aria-label={title} aria-modal="true" className="ui-dialog glass-card" role="dialog"><h2>{title}</h2>{children}</section></div>;
}

export function Drawer({ open, title, children, onClose }: { open: boolean; title: string; children: ReactNode; onClose: () => void }) {
  if (!open) return null;
  return <div className="ui-drawer-backdrop" onMouseDown={(event) => { if (event.target === event.currentTarget) onClose(); }}><aside aria-label={title} aria-modal="true" className="ui-drawer glass-card" role="dialog"><h2>{title}</h2>{children}</aside></div>;
}

export function Tabs({ items, value, onChange }: { items: Array<{ value: string; label: string }>; value: string; onChange: (value: string) => void }) {
  return <div aria-label="Onglets" className="ui-tabs" role="tablist">{items.map((item) => <button aria-selected={value === item.value} className="ui-tab" id={`tab-${item.value}`} key={item.value} onClick={() => onChange(item.value)} role="tab" tabIndex={value === item.value ? 0 : -1} type="button">{item.label}</button>)}</div>;
}

export function Tooltip({ label, children }: { label: string; children: ReactNode }) {
  return <span className="ui-tooltip" title={label}>{children}<span className="sr-only">{label}</span></span>;
}

export { EmptyState, Skeleton };

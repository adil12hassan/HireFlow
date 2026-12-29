import { useId } from "react";
import type {
  ButtonHTMLAttributes,
  InputHTMLAttributes,
  ReactNode,
} from "react";

export function Spinner({ label }: { label: string }) {
  return (
    <span role="status" aria-label={label} className="inline-flex shrink-0">
      <svg
        aria-hidden="true"
        viewBox="0 0 24 24"
        className="h-4 w-4 animate-spin"
        fill="none"
      >
        <circle
          cx="12"
          cy="12"
          r="10"
          stroke="currentColor"
          strokeWidth="3"
          className="opacity-25"
        />
        <path
          d="M22 12a10 10 0 0 0-10-10v3a7 7 0 0 1 7 7h3z"
          fill="currentColor"
          className="opacity-90"
        />
      </svg>
    </span>
  );
}

export function Button({
  variant = "primary",
  loading = false,
  children,
  className = "",
  disabled,
  ...props
}: ButtonHTMLAttributes<HTMLButtonElement> & {
  variant?: "primary" | "secondary";
  loading?: boolean;
}) {
  const styles =
    variant === "primary"
      ? "bg-hf-accent-bg text-white shadow-[0_8px_20px_rgba(10,100,216,0.35)] hover:brightness-110"
      : "bg-hf-solid/80 text-hf-text border border-hf-border hover:bg-hf-solid";
  return (
    <button
      className={`inline-flex items-center justify-center gap-2 rounded-full px-5 py-2.5 text-sm font-medium transition duration-200 ease-out hover:-translate-y-px active:translate-y-0 active:scale-[0.98] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-hf-accent/50 disabled:cursor-not-allowed disabled:opacity-60 disabled:hover:translate-y-0 ${styles} ${className}`}
      disabled={disabled || loading}
      aria-busy={loading || undefined}
      {...props}
    >
      {loading ? <Spinner label="Loading" /> : null}
      {children}
    </button>
  );
}

export function Card({
  children,
  className = "",
}: {
  children: ReactNode;
  className?: string;
}) {
  return (
    <div
      className={`hf-glass rounded-[28px] border border-hf-border shadow-hf transition duration-300 ease-out ${className}`}
    >
      {children}
    </div>
  );
}

/** Mac-style window: title bar with traffic-light dots over glass. */
export function WindowCard({
  title,
  children,
  className = "",
}: {
  title: string;
  children: ReactNode;
  className?: string;
}) {
  return (
    <div
      className={`hf-glass overflow-hidden rounded-[28px] border border-hf-border shadow-hf ${className}`}
    >
      <div className="flex items-center gap-2 border-b border-hf-border/70 px-5 py-3.5">
        <span aria-hidden="true" className="flex gap-2">
          <span className="h-3 w-3 rounded-full bg-[#ff5f57] shadow-inner" />
          <span className="h-3 w-3 rounded-full bg-[#febc2e] shadow-inner" />
          <span className="h-3 w-3 rounded-full bg-[#28c840] shadow-inner" />
        </span>
        <span className="ml-2 text-[13px] font-medium text-hf-muted">
          {title}
        </span>
      </div>
      {children}
    </div>
  );
}

export function Field({
  label,
  error,
  ...props
}: InputHTMLAttributes<HTMLInputElement> & {
  label: string;
  error?: string;
}) {
  const errorId = useId();
  return (
    <label className="block">
      <span className="mb-1.5 block text-sm font-medium text-hf-text">
        {label}
      </span>
      <input
        className="w-full rounded-2xl border border-hf-border bg-hf-solid/90 px-4 py-3 shadow-[inset_0_1px_2px_rgba(0,0,0,0.04)] text-base text-hf-text outline-none transition placeholder:text-hf-muted focus:border-hf-accent focus:ring-2 focus:ring-hf-accent/30 disabled:cursor-not-allowed disabled:opacity-60"
        aria-invalid={error ? true : undefined}
        aria-describedby={error ? errorId : undefined}
        {...props}
      />
      {error ? (
        <span id={errorId} className="mt-1.5 block text-sm text-hf-danger">
          {error}
        </span>
      ) : null}
    </label>
  );
}

export function FormError({ message }: { message: string | null }) {
  if (!message) return null;
  return (
    <p
      role="alert"
      className="rounded-xl border border-hf-danger/30 bg-hf-danger/10 px-4 py-3 text-sm text-hf-danger"
    >
      {message}
    </p>
  );
}

export function FormNotice({ message }: { message: string | null }) {
  if (!message) return null;
  return (
    <p
      role="status"
      className="rounded-xl border border-hf-success/30 bg-hf-success/10 px-4 py-3 text-sm text-hf-success"
    >
      {message}
    </p>
  );
}

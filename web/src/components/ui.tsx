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
      ? "bg-hf-accent text-white hover:opacity-90"
      : "bg-hf-solid text-hf-text border border-hf-border hover:opacity-80";
  return (
    <button
      className={`inline-flex items-center justify-center gap-2 rounded-full px-5 py-2.5 text-sm font-medium transition disabled:cursor-not-allowed disabled:opacity-60 ${styles} ${className}`}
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
      className={`hf-glass rounded-3xl border border-hf-border shadow-hf ${className}`}
    >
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
  return (
    <label className="block">
      <span className="mb-1.5 block text-sm font-medium text-hf-text">
        {label}
      </span>
      <input
        className="w-full rounded-xl border border-hf-border bg-hf-solid px-4 py-2.5 text-base text-hf-text outline-none transition placeholder:text-hf-muted focus:border-hf-accent focus:ring-2 focus:ring-hf-accent/30 disabled:cursor-not-allowed disabled:opacity-60"
        aria-invalid={error ? true : undefined}
        {...props}
      />
      {error ? (
        <span className="mt-1.5 block text-sm text-hf-danger">{error}</span>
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

import type {
  ButtonHTMLAttributes,
  InputHTMLAttributes,
  ReactNode,
} from "react";

export function Button({
  variant = "primary",
  className = "",
  ...props
}: ButtonHTMLAttributes<HTMLButtonElement> & {
  variant?: "primary" | "secondary";
}) {
  const styles =
    variant === "primary"
      ? "bg-hf-accent text-white hover:opacity-90"
      : "bg-hf-solid text-hf-text border border-hf-border hover:opacity-80";
  return (
    <button
      className={`inline-flex items-center justify-center rounded-full px-5 py-2.5 text-sm font-medium transition disabled:cursor-not-allowed disabled:opacity-50 ${styles} ${className}`}
      {...props}
    />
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
        className="w-full rounded-xl border border-hf-border bg-hf-solid px-4 py-2.5 text-base text-hf-text outline-none transition placeholder:text-hf-muted focus:border-hf-accent focus:ring-2 focus:ring-hf-accent/30"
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

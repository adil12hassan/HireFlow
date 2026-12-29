"use client";

import { useId, useState, type InputHTMLAttributes } from "react";

/** Password input with an accessible show/hide eye toggle. */
export function PasswordField({
  label,
  error,
  ...props
}: Omit<InputHTMLAttributes<HTMLInputElement>, "type"> & {
  label: string;
  error?: string;
}) {
  const [visible, setVisible] = useState(false);
  const errorId = useId();
  return (
    <label className="block">
      <span className="mb-1.5 block text-sm font-medium text-hf-text">
        {label}
      </span>
      <span className="relative block">
        <input
          type={visible ? "text" : "password"}
          className="w-full rounded-2xl border border-hf-border bg-hf-solid/90 px-4 py-3 pr-12 shadow-[inset_0_1px_2px_rgba(0,0,0,0.04)] text-base text-hf-text outline-none transition placeholder:text-hf-muted focus:border-hf-accent focus:ring-2 focus:ring-hf-accent/30 disabled:cursor-not-allowed disabled:opacity-60"
          aria-invalid={error ? true : undefined}
          aria-describedby={error ? errorId : undefined}
          {...props}
        />
        <button
          type="button"
          onClick={() => setVisible((v) => !v)}
          aria-label={visible ? "Hide password" : "Show password"}
          aria-pressed={visible}
          tabIndex={-1}
          className="absolute right-2 top-1/2 flex h-9 w-9 -translate-y-1/2 items-center justify-center rounded-full text-hf-muted transition hover:bg-hf-border/40 hover:text-hf-text focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-hf-accent/50"
        >
          {visible ? (
            <svg viewBox="0 0 24 24" className="h-5 w-5" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
              <path d="M3 3l18 18" />
              <path d="M10.6 5.1A9.8 9.8 0 0 1 12 5c7 0 10 7 10 7a17.6 17.6 0 0 1-2.9 3.6M6.6 6.9A16.9 16.9 0 0 0 2 12s3 7 10 7c1.5 0 2.9-.3 4.1-.9" />
              <path d="M9.9 9.9a3 3 0 0 0 4.2 4.2" />
            </svg>
          ) : (
            <svg viewBox="0 0 24 24" className="h-5 w-5" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
              <path d="M2 12s3-7 10-7 10 7 10 7-3 7-10 7-10-7-10-7Z" />
              <circle cx="12" cy="12" r="3" />
            </svg>
          )}
        </button>
      </span>
      {error ? (
        <span id={errorId} className="mt-1.5 block text-sm text-hf-danger">
          {error}
        </span>
      ) : null}
    </label>
  );
}

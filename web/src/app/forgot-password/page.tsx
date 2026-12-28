"use client";

import Link from "next/link";
import { useState, type FormEvent } from "react";
import { AuthShell } from "@/components/AuthShell";
import { Button, Field, FormError, FormNotice } from "@/components/ui";
import { ApiError, authApi } from "@/lib/api";

export default function ForgotPasswordPage() {
  const [email, setEmail] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [fields, setFields] = useState<Record<string, string>>({});
  const [notice, setNotice] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  async function onSubmit(event: FormEvent) {
    event.preventDefault();
    if (busy) return;
    setBusy(true);
    setError(null);
    setFields({});
    setNotice(null);
    try {
      await authApi.forgot(email);
      setNotice(
        "If an account exists for that email, a password reset link is on its way. Check your inbox and spam folder; if it does not arrive in a few minutes, try again.",
      );
    } catch (err) {
      if (err instanceof ApiError) {
        setError(err.message);
        setFields(err.fields);
      } else {
        setError("Something went wrong. Please try again.");
      }
    } finally {
      setBusy(false);
    }
  }

  return (
    <AuthShell
      title="Forgot your password?"
      subtitle="We will email you a reset link."
    >
      <form onSubmit={onSubmit} aria-busy={busy} className="flex flex-col gap-4">
        <FormError message={error} />
        <FormNotice message={notice} />
        <Field
          label="Email"
          type="email"
          autoComplete="email"
          required
          value={email}
          onChange={(e) => setEmail(e.target.value)}
          error={fields.email}
          disabled={busy}
          placeholder="you@example.com"
        />
        <Button
          type="submit"
          loading={busy}
          disabled={busy}
          className="mt-1 w-full py-3"
        >
          {busy ? "Sending..." : "Send reset link"}
        </Button>
        <p className="text-center text-xs leading-relaxed text-hf-muted">
          Reset email is sent by our auth provider (Supabase). Delivery
          depends on the Supabase Auth email settings.
        </p>
      </form>
      <p className="mt-5 text-sm text-hf-muted">
        Remembered it?{" "}
        <Link href="/login" className="text-hf-accent hover:underline">
          Sign in
        </Link>
      </p>
    </AuthShell>
  );
}

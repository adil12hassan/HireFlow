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
    setBusy(true);
    setError(null);
    setFields({});
    setNotice(null);
    try {
      await authApi.forgot(email);
      setNotice(
        "If an account exists for that email, a password reset link is on its way.",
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
      <form onSubmit={onSubmit} className="flex flex-col gap-4">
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
          placeholder="you@example.com"
        />
        <Button type="submit" disabled={busy} className="mt-1 w-full py-3">
          {busy ? "Sending..." : "Send reset link"}
        </Button>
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

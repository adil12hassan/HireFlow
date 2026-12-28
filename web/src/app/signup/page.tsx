"use client";

import Link from "next/link";
import { useState, type FormEvent } from "react";
import { AuthShell } from "@/components/AuthShell";
import { Button, Field, FormError, FormNotice } from "@/components/ui";
import { ApiError, authApi } from "@/lib/api";

export default function SignupPage() {
  const [fullName, setFullName] = useState("");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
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
      await authApi.signup(email, password, fullName);
      setNotice(
        "Check your email for a verification link to finish creating your account.",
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

  async function onResend() {
    if (!email) {
      setError("Enter your email first, then resend the verification link.");
      return;
    }
    setBusy(true);
    setError(null);
    try {
      await authApi.resend(email);
      setNotice("If that email needs verification, a new link is on its way.");
    } catch (err) {
      setError(
        err instanceof ApiError
          ? err.message
          : "Something went wrong. Please try again.",
      );
    } finally {
      setBusy(false);
    }
  }

  return (
    <AuthShell
      title="Create your account"
      subtitle="One account to find work and to hire."
    >
      <form onSubmit={onSubmit} className="flex flex-col gap-4">
        <FormError message={error} />
        <FormNotice message={notice} />
        <Field
          label="Full name"
          type="text"
          autoComplete="name"
          required
          maxLength={100}
          value={fullName}
          onChange={(e) => setFullName(e.target.value)}
          error={fields.fullName}
          placeholder="Your name"
        />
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
        <Field
          label="Password"
          type="password"
          autoComplete="new-password"
          required
          minLength={8}
          maxLength={200}
          value={password}
          onChange={(e) => setPassword(e.target.value)}
          error={fields.password}
          placeholder="At least 8 characters"
        />
        <Button type="submit" disabled={busy} className="mt-1 w-full py-3">
          {busy ? "Creating account..." : "Create account"}
        </Button>
      </form>
      <div className="mt-5 flex flex-col gap-2 text-sm text-hf-muted">
        <p>
          Already signed up but no email?{" "}
          <button
            type="button"
            onClick={onResend}
            disabled={busy}
            className="text-hf-accent hover:underline disabled:opacity-50"
          >
            Resend verification
          </button>
        </p>
        <p>
          Already have an account?{" "}
          <Link href="/login" className="text-hf-accent hover:underline">
            Sign in
          </Link>
        </p>
      </div>
    </AuthShell>
  );
}

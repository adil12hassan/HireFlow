"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useState, type FormEvent } from "react";
import { AuthShell } from "@/components/AuthShell";
import { PasswordField } from "@/components/PasswordField";
import { Button, Field, FormError, FormNotice } from "@/components/ui";
import { ApiError, authApi, emailFailureMessage, isSuccess } from "@/lib/api";

export default function SignupPage() {
  const router = useRouter();
  const [fullName, setFullName] = useState("");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [fields, setFields] = useState<Record<string, string>>({});
  const [notice, setNotice] = useState<string | null>(null);
  const [busy, setBusy] = useState<"signup" | "resend" | null>(null);

  async function onSubmit(event: FormEvent) {
    event.preventDefault();
    if (busy) return;
    setBusy("signup");
    setError(null);
    setFields({});
    setNotice(null);
    try {
      const result = await authApi.signup(email, password, fullName);
      if (isSuccess(result)) {
        const query = new URLSearchParams({
          context: "signup",
          email: email.trim(),
        });
        router.push(`/check-email?${query.toString()}`);
        return;
      }
      setError("Your email could not be delivered. Kindly try again.");
    } catch (err) {
      if (err instanceof ApiError && Object.keys(err.fields).length > 0) {
        setError(err.message);
        setFields(err.fields);
      } else {
        setError(emailFailureMessage(err));
      }
    } finally {
      setBusy(null);
    }
  }

  async function onResend() {
    if (busy) return;
    if (!email) {
      setError("Enter your email first, then resend the verification link.");
      return;
    }
    setBusy("resend");
    setError(null);
    setNotice(null);
    try {
      const result = await authApi.resend(email);
      if (isSuccess(result)) {
        const query = new URLSearchParams({
          context: "signup",
          email: email.trim(),
        });
        router.push(`/check-email?${query.toString()}`);
        return;
      }
      setError("Your email could not be delivered. Kindly try again.");
    } catch (err) {
      setError(emailFailureMessage(err));
    } finally {
      setBusy(null);
    }
  }

  return (
    <AuthShell
      title="Create your account"
      subtitle="One account to find work and to hire."
    >
      <form onSubmit={onSubmit} aria-busy={busy !== null} className="flex flex-col gap-4">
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
          disabled={busy !== null}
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
          disabled={busy !== null}
          placeholder="you@example.com"
        />
        <PasswordField
          label="Password"
          autoComplete="new-password"
          required
          minLength={8}
          maxLength={200}
          value={password}
          onChange={(e) => setPassword(e.target.value)}
          error={fields.password}
          disabled={busy !== null}
          placeholder="At least 8 characters"
        />
        <Button
          type="submit"
          loading={busy === "signup"}
          disabled={busy !== null}
          className="mt-1 w-full py-3"
        >
          {busy === "signup" ? "Creating account..." : "Create account"}
        </Button>
        <p className="text-center text-xs leading-relaxed text-hf-muted">
          Verification email is sent by our auth provider (Supabase), not by
          the HireFlow server. If it cannot be delivered, this page will
          say so clearly instead of pretending it was sent.
        </p>
      </form>
      <div className="mt-5 flex flex-col gap-2 text-sm text-hf-muted">
        <p>
          Already signed up but no email?{" "}
          <button
            type="button"
            onClick={onResend}
            disabled={busy !== null}
            aria-busy={busy === "resend" || undefined}
            className="text-hf-accent hover:underline disabled:cursor-not-allowed disabled:opacity-50"
          >
            {busy === "resend" ? "Sending..." : "Resend verification"}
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

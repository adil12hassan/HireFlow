"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useState, type FormEvent } from "react";
import { AuthShell } from "@/components/AuthShell";
import { AuthVisual } from "@/components/AuthVisual";
import { PasswordField } from "@/components/PasswordField";
import { Button, Field, FormError, FormNotice } from "@/components/ui";
import {
  ApiError,
  authApi,
  emailFailureMessage,
  isSuccess,
  verifySession,
} from "@/lib/api";

export default function LoginPage() {
  const router = useRouter();
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [fields, setFields] = useState<Record<string, string>>({});
  const [notice, setNotice] = useState<string | null>(null);
  const [busy, setBusy] = useState<"login" | "resend" | null>(null);
  const [needsVerify, setNeedsVerify] = useState(false);

  async function onSubmit(event: FormEvent) {
    event.preventDefault();
    if (busy) return;
    setBusy("login");
    setError(null);
    setFields({});
    setNotice(null);
    setNeedsVerify(false);
    try {
      await authApi.login(email, password);
      // Do not redirect on faith: confirm the session cookie
      // stuck, otherwise /home would say "not signed in".
      const signedIn = await verifySession();
      if (signedIn) {
        router.push("/home");
      } else {
        setError(
          "You signed in, but the session could not be saved in this browser. " +
            "Check the HireFlow server is running, open the site via " +
            "http://localhost:3000, and for local testing keep " +
            "COOKIE_SECURE=false in server/.env, then try again.",
        );
      }
    } catch (err) {
      if (err instanceof ApiError && err.code === "email_not_confirmed") {
        // Right password, unverified email: show the verify panel
        // with a resend button instead of a dead-end error.
        setNeedsVerify(true);
      } else if (err instanceof ApiError) {
        setError(err.message);
        setFields(err.fields);
      } else {
        setError("Something went wrong. Please try again.");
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
        setNotice(
          "Verification email sent. Check your mailbox, including the spam folder, and click the link to sign in automatically.",
        );
      } else {
        setError("Your email could not be delivered. Kindly try again.");
      }
    } catch (err) {
      setError(emailFailureMessage(err));
    } finally {
      setBusy(null);
    }
  }

  return (
    <AuthShell
      title="Welcome back"
      subtitle="Sign in to your HireFlow account."
      visual={<AuthVisual />}
    >
      <form onSubmit={onSubmit} aria-busy={busy !== null} className="flex flex-col gap-4">
        <FormError message={error} />
        <FormNotice message={notice} />
        {needsVerify ? (
          <div className="hf-rise rounded-3xl border border-hf-accent/30 bg-hf-accent/10 px-5 py-4">
            <p className="font-medium">Please verify your email first</p>
            <p className="mt-1 text-sm leading-relaxed text-hf-muted">
              Your password is correct, but this account is not verified
              yet. We will send a verification link to{" "}
              <span className="font-medium text-hf-text">{email}</span>.
              Click it and you will be signed in automatically.
            </p>
            <Button
              type="button"
              loading={busy === "resend"}
              disabled={busy !== null}
              onClick={onResend}
              className="mt-3 w-full py-2.5"
            >
              {busy === "resend"
                ? "Sending..."
                : "Send verification email"}
            </Button>
          </div>
        ) : null}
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
          autoComplete="current-password"
          required
          value={password}
          onChange={(e) => setPassword(e.target.value)}
          error={fields.password}
          disabled={busy !== null}
          placeholder="Your password"
        />
        <Button
          type="submit"
          loading={busy === "login"}
          disabled={busy !== null}
          className="mt-1 w-full py-3"
        >
          {busy === "login" ? "Signing in..." : "Sign in"}
        </Button>
        {busy === "login" ? (
          <p role="status" className="text-center text-sm text-hf-muted">
            Checking your details...
          </p>
        ) : null}
      </form>
      <div className="mt-5 flex flex-col gap-2 text-sm text-hf-muted">
        <p>
          <Link href="/forgot-password" className="text-hf-accent hover:underline">
            Forgot your password?
          </Link>
        </p>
        <p>
          Need a verification link?{" "}
          <button
            type="button"
            onClick={onResend}
            disabled={busy !== null}
            aria-busy={busy === "resend" || undefined}
            className="text-hf-accent hover:underline disabled:cursor-not-allowed disabled:opacity-50"
          >
            {busy === "resend" ? "Sending..." : "Resend it"}
          </button>
        </p>
        <p>
          New to HireFlow?{" "}
          <Link href="/signup" className="text-hf-accent hover:underline">
            Create an account
          </Link>
        </p>
      </div>
    </AuthShell>
  );
}

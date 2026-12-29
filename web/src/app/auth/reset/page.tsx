"use client";

import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { Suspense, useEffect, useState, type FormEvent } from "react";
import { AuthShell } from "@/components/AuthShell";
import { PasswordField } from "@/components/PasswordField";
import { Button, FormError } from "@/components/ui";
import { ApiError, authApi } from "@/lib/api";

function ResetInner() {
  const router = useRouter();
  const params = useSearchParams();
  const tokenHash = params.get("token_hash");
  const [password, setPassword] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [fields, setFields] = useState<Record<string, string>>({});
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    if (tokenHash) {
      // Keep the one-time token out of the address bar and history.
      window.history.replaceState(null, "", "/auth/reset");
    }
  }, [tokenHash]);

  async function onSubmit(event: FormEvent) {
    event.preventDefault();
    if (busy) return;
    if (!tokenHash) {
      setError("This reset link is missing its token. Request a new one.");
      return;
    }
    setBusy(true);
    setError(null);
    setFields({});
    try {
      await authApi.reset(tokenHash, password);
      router.push("/home");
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
    <AuthShell title="Set a new password" subtitle="Choose a password of at least 8 characters.">
      <form onSubmit={onSubmit} aria-busy={busy} className="flex flex-col gap-4">
        <FormError message={error} />
        {!tokenHash ? (
          <p className="text-sm text-hf-muted">
            This page needs the link from your reset email.{" "}
            <Link href="/forgot-password" className="text-hf-accent hover:underline">
              Request a new reset link
            </Link>
          </p>
        ) : null}
        <PasswordField
          label="New password"
          autoComplete="new-password"
          required
          minLength={8}
          maxLength={200}
          value={password}
          onChange={(e) => setPassword(e.target.value)}
          error={fields.newPassword}
          disabled={busy}
          placeholder="At least 8 characters"
        />
        <Button
          type="submit"
          loading={busy}
          disabled={busy || !tokenHash}
          className="mt-1 w-full py-3"
        >
          {busy ? "Saving..." : "Save new password"}
        </Button>
      </form>
      <p className="mt-5 text-sm text-hf-muted">
        <Link href="/login" className="text-hf-accent hover:underline">
          Back to sign in
        </Link>
      </p>
    </AuthShell>
  );
}

export default function ResetPage() {
  return (
    <Suspense>
      <ResetInner />
    </Suspense>
  );
}
